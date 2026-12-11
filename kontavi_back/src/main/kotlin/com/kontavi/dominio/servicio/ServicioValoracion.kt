package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.Movimiento
import com.kontavi.dominio.modelo.TipoTransaccion
import com.kontavi.dominio.modelo.Transaccion
import com.kontavi.dominio.modelo.TransaccionValorada
import com.kontavi.dominio.puertos.salida.ClienteProveedorPrecios
import com.kontavi.dominio.puertos.salida.ClienteTRM
import com.kontavi.dominio.puertos.salida.RepositorioPrecios
import com.kontavi.dominio.puertos.salida.RepositorioTrm
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ServicioValoracion(
    private val repositorioPrecios: RepositorioPrecios,
    private val proveedorPrecios: ClienteProveedorPrecios,
    private val repositorioTrm: RepositorioTrm,
    private val clienteTrm: ClienteTRM,
    private val toleranciaPrecio: Duration = Duration.ofHours(24),
    private val zona: ZoneId = ClasificadorFiscal.ZONA_COLOMBIA,
) {
    fun valorar(transacciones: List<Transaccion>): List<TransaccionValorada> {
        if (transacciones.isEmpty()) return emptyList()
        val advertenciasGlobales = mutableListOf<String>()
        val trms = cargarTrm(transacciones, advertenciasGlobales)
        precargarPrecios(transacciones, advertenciasGlobales)

        val valoradas = transacciones.map { tx ->
            val advertencias = mutableListOf<String>()
            val trm = trms[fechaLocal(tx.fecha)]
            if (trm == null) advertencias += "No hay TRM para ${fechaLocal(tx.fecha)}."
            val valor = movimientosAValorar(tx).firstNotNullOfOrNull { valorEnCop(it, tx.fecha, trm) }
            if (valor == null && trm != null) advertencias += "No se encontró precio para valorar ${tx.tipo} ${tx.idExterno}."
            val comision = tx.comision?.let { valorEnCop(it, tx.fecha, trm) }
            if (tx.comision != null && comision == null) advertencias += "Comisión sin valorar en ${tx.idExterno}: se toma como 0."
            TransaccionValorada(tx, valor?.cop(), comision?.cop(), trm, advertencias)
        }
        return if (advertenciasGlobales.isEmpty()) valoradas else {
            listOf(valoradas.first().let { it.copy(advertencias = advertenciasGlobales + it.advertencias) }) + valoradas.drop(1)
        }
    }

    private fun movimientosAValorar(tx: Transaccion): List<Movimiento> = when (tx.tipo) {
        TipoTransaccion.COMPRA -> listOfNotNull(tx.salida, tx.entrada)
        TipoTransaccion.VENTA, TipoTransaccion.PERMUTA -> listOfNotNull(tx.entrada, tx.salida)
        TipoTransaccion.DEPOSITO, TipoTransaccion.RECOMPENSA -> listOfNotNull(tx.entrada)
        TipoTransaccion.RETIRO -> listOfNotNull(tx.salida)
    }

    private fun valorEnCop(movimiento: Movimiento, fecha: Instant, trm: BigDecimal?): BigDecimal? = when {
        movimiento.activo == "COP" -> movimiento.cantidad
        movimiento.activo == "USD" -> trm?.let { movimiento.cantidad * it }
        movimiento.esFiat -> null
        trm == null -> null
        else -> repositorioPrecios.buscarMasCercano(movimiento.activo, fecha, toleranciaPrecio)
            ?.let { movimiento.cantidad * it.precioUsd * trm }
    }

    private fun fechaLocal(instante: Instant): LocalDate = instante.atZone(zona).toLocalDate()

    private fun cargarTrm(transacciones: List<Transaccion>, advertencias: MutableList<String>): Map<LocalDate, BigDecimal> {
        val fechas = transacciones.map { fechaLocal(it.fecha) }.toSortedSet()
        val resultado = mutableMapOf<LocalDate, BigDecimal>()
        val faltantes = mutableListOf<LocalDate>()
        for (fecha in fechas) {
            val guardada = repositorioTrm.buscar(fecha)
            if (guardada != null) resultado[fecha] = guardada.copPorUsd else faltantes += fecha
        }
        if (faltantes.isNotEmpty()) {
            try {
                val descargadas = clienteTrm.obtenerTrm(faltantes.first(), faltantes.last())
                repositorioTrm.guardarTodas(descargadas)
                val porFecha = descargadas.associate { it.fecha to it.copPorUsd }
                faltantes.forEach { fecha -> porFecha[fecha]?.let { resultado[fecha] = it } }
            } catch (e: RuntimeException) {
                advertencias += "No se pudo consultar la TRM histórica: ${e.message}"
            }
        }
        return resultado
    }

    private fun precargarPrecios(transacciones: List<Transaccion>, advertencias: MutableList<String>) {
        val necesarios = transacciones.flatMap { tx ->
            val legs = movimientosAValorar(tx)
            val conFiatDirecto = legs.firstOrNull()?.activo in setOf("COP", "USD")
            val cripto = if (conFiatDirecto) emptyList() else legs.filterNot { it.esFiat }
            (cripto + listOfNotNull(tx.comision?.takeUnless { it.esFiat })).map { it.activo to tx.fecha }
        }

        necesarios.groupBy({ it.first }, { it.second }).forEach { (activo, instantes) ->
            if (!proveedorPrecios.soporta(activo)) {
                advertencias += "El proveedor de precios no reconoce el activo $activo."
                return@forEach
            }
            val sinCache = instantes.distinct().sorted()
                .filter { repositorioPrecios.buscarMasCercano(activo, it, toleranciaPrecio) == null }
            agruparEnVentanas(sinCache).forEach { (desde, hasta) ->
                try {
                    repositorioPrecios.guardarTodos(proveedorPrecios.obtenerPrecios(activo, desde, hasta))
                } catch (e: RuntimeException) {
                    advertencias += "No se pudo obtener el precio de $activo entre $desde y $hasta: ${e.message}"
                }
            }
        }
    }

    private fun agruparEnVentanas(instantes: List<Instant>): List<Pair<Instant, Instant>> {
        val ventanas = mutableListOf<Pair<Instant, Instant>>()
        var inicio: Instant? = null
        var fin: Instant? = null
        for (instante in instantes) {
            if (inicio == null || instante > inicio.plus(VENTANA_MAXIMA)) {
                if (inicio != null) ventanas += inicio.minus(MARGEN) to fin!!.plus(MARGEN)
                inicio = instante
            }
            fin = instante
        }
        if (inicio != null) ventanas += inicio.minus(MARGEN) to fin!!.plus(MARGEN)
        return ventanas
    }

    private companion object {
        val VENTANA_MAXIMA: Duration = Duration.ofDays(85)
        val MARGEN: Duration = Duration.ofHours(3)
    }
}
