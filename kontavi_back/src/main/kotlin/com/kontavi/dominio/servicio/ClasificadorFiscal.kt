package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.CategoriaFiscal
import com.kontavi.dominio.modelo.EvaluacionUmbral
import com.kontavi.dominio.modelo.GananciaRealizada
import com.kontavi.dominio.modelo.OperacionReporte
import com.kontavi.dominio.modelo.ParametrosFiscales
import com.kontavi.dominio.modelo.ResumenCategoria
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class ClasificadorFiscal(private val zona: ZoneId = ZONA_COLOMBIA) {
    fun categorizar(ganancia: GananciaRealizada, parametros: ParametrosFiscales): OperacionReporte {
        val adquisicion = ganancia.fechaAdquisicion.atZone(zona).toLocalDate()
        val enajenacion = ganancia.fecha.atZone(zona).toLocalDate()
        val dias = ChronoUnit.DAYS.between(adquisicion, enajenacion)
        val cumplePlazo = !adquisicion.plusYears(parametros.aniosTenenciaGananciaOcasional).isAfter(enajenacion)
        val categoria = if (cumplePlazo) CategoriaFiscal.GANANCIA_OCASIONAL else CategoriaFiscal.RENTA_LIQUIDA_CEDULA_GENERAL
        return OperacionReporte(ganancia, categoria, dias)
    }

    fun resumir(operaciones: List<OperacionReporte>): List<ResumenCategoria> =
        CategoriaFiscal.entries.map { categoria ->
            val delaCategoria = operaciones.filter { it.categoria == categoria }
            val ingresos = delaCategoria.sumaDe { it.ganancia.ingresoCop }
            val costos = delaCategoria.sumaDe { it.ganancia.costoCop }
            ResumenCategoria(
                categoria = categoria,
                operaciones = delaCategoria.map { it.ganancia.transaccionId }.distinct().size,
                ingresosCop = ingresos.cop(),
                costosCop = costos.cop(),
                gananciaNetaCop = (ingresos - costos).cop(),
            )
        }

    fun impuestoGananciaOcasional(resumen: List<ResumenCategoria>, parametros: ParametrosFiscales): BigDecimal {
        val neta = resumen.firstOrNull { it.categoria == CategoriaFiscal.GANANCIA_OCASIONAL }?.gananciaNetaCop ?: BigDecimal.ZERO
        return neta.max(BigDecimal.ZERO).multiply(parametros.tarifaGananciaOcasional).cop()
    }

    fun evaluarUmbrales(
        parametros: ParametrosFiscales,
        ingresosBrutosCop: BigDecimal,
        patrimonioCop: BigDecimal,
        totalMovidoCop: BigDecimal,
    ): List<EvaluacionUmbral> = listOf(
        umbral(
            "Ingresos brutos",
            "Ingresos por ventas, permutas y recompensas cripto frente al tope de ingresos brutos del año.",
            parametros.topeIngresosBrutosUvt, parametros, ingresosBrutosCop,
        ),
        umbral(
            "Patrimonio bruto",
            "Costo fiscal de los criptoactivos al 31 de diciembre frente al tope de patrimonio bruto.",
            parametros.topePatrimonioBrutoUvt, parametros, patrimonioCop,
        ),
        umbral(
            "Movimientos",
            "Total comprado y vendido en el año frente al tope de compras, consumos y consignaciones.",
            parametros.topeMovimientosUvt, parametros, totalMovidoCop,
        ),
    )

    private fun umbral(nombre: String, descripcion: String, topeUvt: BigDecimal, parametros: ParametrosFiscales, valor: BigDecimal) =
        EvaluacionUmbral(nombre, descripcion, topeUvt, (topeUvt * parametros.uvt).cop(), valor.cop())

    companion object {
        val ZONA_COLOMBIA: ZoneId = ZoneId.of("America/Bogota")
    }
}

internal fun BigDecimal.cop(): BigDecimal = setScale(2, RoundingMode.HALF_UP)

internal inline fun <T> Iterable<T>.sumaDe(selector: (T) -> BigDecimal): BigDecimal =
    fold(BigDecimal.ZERO) { acc, item -> acc + selector(item) }
