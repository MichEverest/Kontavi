package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.Confianza
import com.kontavi.dominio.modelo.DatosInvalidos
import com.kontavi.dominio.modelo.DocumentoExportado
import com.kontavi.dominio.modelo.FormatoExportacion
import com.kontavi.dominio.modelo.GananciaMensual
import com.kontavi.dominio.modelo.MetodoCosteo
import com.kontavi.dominio.modelo.ReporteFiscal
import com.kontavi.dominio.modelo.ResultadoCalculo
import com.kontavi.dominio.modelo.TipoTransaccion
import com.kontavi.dominio.modelo.TransaccionValorada
import com.kontavi.dominio.puertos.entrada.ExportarReporteUseCase
import com.kontavi.dominio.puertos.entrada.GenerarReporteUseCase
import com.kontavi.dominio.puertos.salida.ExportadorReporte
import com.kontavi.dominio.puertos.salida.ProveedorParametrosFiscales
import com.kontavi.dominio.puertos.salida.RepositorioTransacciones
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

class ServicioReporte(
    private val repositorioTransacciones: RepositorioTransacciones,
    private val valoracion: ServicioValoracion,
    private val calculadora: CalculadoraGanancias,
    private val clasificador: ClasificadorFiscal,
    private val parametrosFiscales: ProveedorParametrosFiscales,
    private val exportadores: List<ExportadorReporte>,
    private val reloj: Clock,
    private val zona: ZoneId = ClasificadorFiscal.ZONA_COLOMBIA,
) : GenerarReporteUseCase, ExportarReporteUseCase {
    override fun generar(usuarioId: String, anio: Int, metodo: MetodoCosteo): ReporteFiscal {
        if (anio < 2009 || anio > LocalDate.now(reloj.withZone(zona)).year) throw DatosInvalidos("Año fuera de rango: $anio")
        val parametros = parametrosFiscales.obtener(anio)
        val inicio = LocalDate.of(anio, 1, 1).atStartOfDay(zona).toInstant()
        val fin = LocalDate.of(anio + 1, 1, 1).atStartOfDay(zona).toInstant()
        fun delAnio(instante: Instant) = !instante.isBefore(inicio) && instante.isBefore(fin)

        val historial = repositorioTransacciones.listar(usuarioId, hasta = fin)
        val valoradas = valoracion.valorar(historial)
        val resultado = calculadora.calcular(valoradas, metodo)

        val operaciones = resultado.ganancias.filter { delAnio(it.fecha) }.map { clasificador.categorizar(it, parametros) }
        val categorias = clasificador.resumir(operaciones)
        val recompensas = resultado.recompensas.filter { delAnio(it.fecha) }.sumaDe { it.valorCop }
        val ingresosVentas = operaciones.sumaDe { it.ganancia.ingresoCop }
        val costos = operaciones.sumaDe { it.ganancia.costoCop }
        val totalMovido = valoradas
            .filter { delAnio(it.transaccion.fecha) && it.transaccion.tipo in TIPOS_INTERCAMBIO }
            .sumaDe { it.valorCop ?: BigDecimal.ZERO }
        val patrimonio = resultado.posicionesFinales.sumaDe { it.costoCop }
        val ingresosBrutos = ingresosVentas + recompensas

        val mensual = (1..12).map { mes ->
            val ganancia = operaciones.filter { it.ganancia.fecha.atZone(zona).monthValue == mes }.sumaDe { it.ganancia.gananciaCop }
            GananciaMensual(mes, ganancia.cop())
        }

        return ReporteFiscal(
            usuarioId = usuarioId,
            anio = anio,
            metodo = metodo,
            parametros = parametros,
            totalMovidoCop = totalMovido.cop(),
            ingresosBrutosCop = ingresosBrutos.cop(),
            costosCop = costos.cop(),
            gananciaNetaCop = (ingresosVentas - costos).cop(),
            recompensasCop = recompensas.cop(),
            categorias = categorias,
            impuestoGananciaOcasionalEstimadoCop = clasificador.impuestoGananciaOcasional(categorias, parametros),
            umbrales = clasificador.evaluarUmbrales(parametros, ingresosBrutos, patrimonio, totalMovido),
            posicionesAlCierre = resultado.posicionesFinales.map { it.copy(costoCop = it.costoCop.cop()) },
            patrimonioCriptoCostoFiscalCop = patrimonio.cop(),
            operaciones = operaciones.sortedBy { it.ganancia.fecha },
            gananciaMensual = mensual,
            confianza = evaluarConfianza(valoradas, resultado, ::delAnio),
            generadoEn = reloj.instant(),
        )
    }

    override fun exportar(usuarioId: String, anio: Int, metodo: MetodoCosteo, formato: FormatoExportacion): DocumentoExportado {
        val exportador = exportadores.firstOrNull { it.formato == formato }
            ?: throw DatosInvalidos("Formato de exportación no disponible: $formato")
        return exportador.exportar(generar(usuarioId, anio, metodo))
    }

    private fun evaluarConfianza(
        valoradas: List<TransaccionValorada>,
        resultado: ResultadoCalculo,
        delAnio: (Instant) -> Boolean,
    ): Confianza {
        val relevantes = valoradas.filter { it.transaccion.tipo in TIPOS_CON_EFECTO }
        val fraccionValoradas = if (relevantes.isEmpty()) 1.0 else relevantes.count { it.valorada }.toDouble() / relevantes.size

        val gananciasAnio = resultado.ganancias.filter { delAnio(it.fecha) }
        val ingresoTotal = gananciasAnio.sumaDe { it.ingresoCop.abs() }
        val ingresoConocido = gananciasAnio.filter { it.costoConocido }.sumaDe { it.ingresoCop.abs() }
        val fraccionCosto = if (ingresoTotal.signum() == 0) 1.0 else ingresoConocido.toDouble() / ingresoTotal.toDouble()

        val advertencias = (valoradas.flatMap { it.advertencias } + resultado.advertencias).distinct()
        return Confianza(
            puntaje = (100 * (0.5 * fraccionValoradas + 0.5 * fraccionCosto)).roundToInt().coerceIn(0, 100),
            advertencias = advertencias.take(MAX_ADVERTENCIAS) +
                listOfNotNull("… y ${advertencias.size - MAX_ADVERTENCIAS} advertencias más.".takeIf { advertencias.size > MAX_ADVERTENCIAS }),
        )
    }

    private companion object {
        const val MAX_ADVERTENCIAS = 50
        val TIPOS_INTERCAMBIO = setOf(TipoTransaccion.COMPRA, TipoTransaccion.VENTA, TipoTransaccion.PERMUTA)
        val TIPOS_CON_EFECTO = TIPOS_INTERCAMBIO + TipoTransaccion.RECOMPENSA
    }
}
