package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.GananciaRealizada
import com.kontavi.dominio.modelo.IngresoRecompensa
import com.kontavi.dominio.modelo.MetodoCosteo
import com.kontavi.dominio.modelo.Movimiento
import com.kontavi.dominio.modelo.Posicion
import com.kontavi.dominio.modelo.ResultadoCalculo
import com.kontavi.dominio.modelo.TipoTransaccion
import com.kontavi.dominio.modelo.TransaccionValorada
import java.math.BigDecimal
import java.math.MathContext
import java.time.Instant

class CalculadoraGanancias {
    fun calcular(transacciones: List<TransaccionValorada>, metodo: MetodoCosteo): ResultadoCalculo {
        val inventarios = mutableMapOf<String, Inventario>()
        val ganancias = mutableListOf<GananciaRealizada>()
        val recompensas = mutableListOf<IngresoRecompensa>()
        val advertencias = mutableListOf<String>()

        fun inventario(activo: String) = inventarios.getOrPut(activo) { Inventario() }

        val ordenadas = transacciones.sortedWith(
            compareBy<TransaccionValorada> { it.transaccion.fecha }.thenBy { PRIORIDAD.getValue(it.transaccion.tipo) },
        )

        for (valorada in ordenadas) {
            val tx = valorada.transaccion
            val comisionCop = valorada.comisionCop ?: BigDecimal.ZERO
            val referencia = "${tx.tipo} ${tx.idExterno} (${tx.fecha})"

            when (tx.tipo) {
                TipoTransaccion.COMPRA -> {
                    val entrada = tx.entrada!!
                    val costo = valorada.valorCop?.plus(comisionCop)
                    if (costo == null) advertencias += "Sin valor en COP para $referencia: el lote queda con costo 0."
                    inventario(entrada.activo).agregar(tx.fecha, entrada.cantidad, costo ?: BigDecimal.ZERO, costo != null)
                }

                TipoTransaccion.RECOMPENSA -> {
                    val entrada = tx.entrada!!
                    val valor = valorada.valorCop
                    if (valor == null) {
                        advertencias += "Sin valor en COP para $referencia: no se registra el ingreso."
                    } else {
                        recompensas += IngresoRecompensa(tx.id, tx.fecha, entrada.activo, entrada.cantidad, valor)
                    }
                    inventario(entrada.activo).agregar(tx.fecha, entrada.cantidad, valor ?: BigDecimal.ZERO, valor != null)
                }

                TipoTransaccion.VENTA, TipoTransaccion.PERMUTA -> {
                    val salida = tx.salida!!
                    val porciones = inventario(salida.activo).retirar(salida.cantidad, metodo, tx.fecha)
                    if (porciones.any { !it.costoConocido }) {
                        advertencias += "Se enajenaron más ${salida.activo} de los registrados en $referencia: el faltante se calcula con costo 0."
                    }
                    val valor = valorada.valorCop
                    if (valor == null) {
                        advertencias += "Sin valor en COP para $referencia: no se calcula su ganancia."
                    } else {
                        ganancias += repartirIngreso(tx.id, tx.tipo, tx.fecha, salida.activo, valor - comisionCop, porciones)
                    }
                    if (tx.tipo == TipoTransaccion.PERMUTA) {
                        val entrada = tx.entrada!!
                        inventario(entrada.activo).agregar(tx.fecha, entrada.cantidad, valor ?: BigDecimal.ZERO, valor != null)
                    }
                }

                TipoTransaccion.DEPOSITO, TipoTransaccion.RETIRO -> Unit
            }

            tx.comision?.takeUnless(Movimiento::esFiat)?.let { comision ->
                inventario(comision.activo).retirar(comision.cantidad, metodo, tx.fecha)
            }
        }

        val posiciones = inventarios
            .filter { (_, inv) -> inv.cantidad.signum() > 0 }
            .map { (activo, inv) -> Posicion(activo, inv.cantidad, inv.costoTotal) }
            .sortedByDescending { it.costoCop }

        return ResultadoCalculo(metodo, ganancias, recompensas, posiciones, advertencias)
    }

    private fun repartirIngreso(
        transaccionId: java.util.UUID,
        tipo: TipoTransaccion,
        fecha: Instant,
        activo: String,
        ingresoTotal: BigDecimal,
        porciones: List<Porcion>,
    ): List<GananciaRealizada> {
        val cantidadTotal = porciones.fold(BigDecimal.ZERO) { acc, p -> acc + p.cantidad }
        var ingresoAsignado = BigDecimal.ZERO
        return porciones.mapIndexed { i, porcion ->
            val ingreso = if (i == porciones.lastIndex) {
                ingresoTotal - ingresoAsignado
            } else {
                ingresoTotal.multiply(porcion.cantidad).divide(cantidadTotal, MC)
            }
            ingresoAsignado += ingreso
            GananciaRealizada(
                transaccionId = transaccionId,
                tipo = tipo,
                fecha = fecha,
                activo = activo,
                cantidad = porcion.cantidad,
                ingresoCop = ingreso,
                costoCop = porcion.costo,
                fechaAdquisicion = porcion.fechaAdquisicion,
                costoConocido = porcion.costoConocido,
            )
        }
    }

    private class Lote(val fecha: Instant, var cantidad: BigDecimal, val costoUnitario: BigDecimal, val costoConocido: Boolean)

    private data class Porcion(val fechaAdquisicion: Instant, val cantidad: BigDecimal, val costo: BigDecimal, val costoConocido: Boolean)

    private class Inventario {
        private val lotes = ArrayDeque<Lote>()
        var costoTotal: BigDecimal = BigDecimal.ZERO
            private set

        val cantidad: BigDecimal get() = lotes.fold(BigDecimal.ZERO) { acc, l -> acc + l.cantidad }

        fun agregar(fecha: Instant, cantidad: BigDecimal, costo: BigDecimal, costoConocido: Boolean) {
            lotes.addLast(Lote(fecha, cantidad, costo.divide(cantidad, MC), costoConocido))
            costoTotal += costo
        }

        fun retirar(cantidadARetirar: BigDecimal, metodo: MetodoCosteo, fechaOperacion: Instant): List<Porcion> {
            val disponible = cantidad
            val costoPromedio = if (disponible.signum() > 0) costoTotal.divide(disponible, MC) else BigDecimal.ZERO
            val porciones = mutableListOf<Porcion>()
            var pendiente = cantidadARetirar

            while (pendiente.signum() > 0 && lotes.isNotEmpty()) {
                val lote = lotes.first()
                val tomada = pendiente.min(lote.cantidad)
                val costoUnitario = when (metodo) {
                    MetodoCosteo.PROMEDIO_PONDERADO -> costoPromedio
                    MetodoCosteo.FIFO -> lote.costoUnitario
                }
                porciones += Porcion(lote.fecha, tomada, tomada.multiply(costoUnitario, MC), lote.costoConocido)
                lote.cantidad -= tomada
                pendiente -= tomada
                if (lote.cantidad.signum() == 0) lotes.removeFirst()
            }

            costoTotal -= porciones.fold(BigDecimal.ZERO) { acc, p -> acc + p.costo }

            if (lotes.isEmpty() || costoTotal.signum() < 0) costoTotal = BigDecimal.ZERO

            if (pendiente.signum() > 0) {
                porciones += Porcion(fechaOperacion, pendiente, BigDecimal.ZERO, costoConocido = false)
            }
            return porciones
        }
    }

    private companion object {
        val MC: MathContext = MathContext.DECIMAL128

        val PRIORIDAD = mapOf(
            TipoTransaccion.COMPRA to 0,
            TipoTransaccion.RECOMPENSA to 1,
            TipoTransaccion.DEPOSITO to 2,
            TipoTransaccion.PERMUTA to 3,
            TipoTransaccion.VENTA to 4,
            TipoTransaccion.RETIRO to 5,
        )
    }
}
