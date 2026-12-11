package com.kontavi.infraestructura.clientesexternos.exchanges

import com.kontavi.dominio.modelo.Activos
import com.kontavi.dominio.modelo.DatosInvalidos
import com.kontavi.dominio.modelo.Movimiento
import com.kontavi.dominio.puertos.salida.Exchange
import com.kontavi.dominio.puertos.salida.LecturaExportacion
import com.kontavi.dominio.puertos.salida.LectorExportacionExchange
import com.kontavi.dominio.puertos.salida.OperacionExchange
import java.io.InputStream
import java.math.BigDecimal

class LectorBinance : LectorExportacionExchange {
    override val exchange = Exchange.BINANCE

    override fun leer(contenido: InputStream): LecturaExportacion {
        val csv = LectorCsv.leer(contenido)
        if (!csv.tieneColumnas("UTC_Time", "Operation", "Coin", "Change")) {
            throw DatosInvalidos("El archivo no parece un historial de transacciones de Binance (faltan UTC_Time, Operation, Coin o Change)")
        }

        val operaciones = mutableListOf<OperacionExchange>()
        val ignoradas = mutableListOf<String>()
        val partesDeIntercambio = mutableListOf<Parte>()

        for (fila in csv.filas) {
            val operacion = fila.requerido("Operation")
            val parte = Parte(
                hora = fila.requerido("UTC_Time"),
                cuenta = fila.texto("Account") ?: "Spot",
                operacion = operacion,
                activo = Activos.normalizar(fila.requerido("Coin")),
                cambio = fila.decimal("Change") ?: BigDecimal.ZERO,
                fila = fila.numero,
            )
            if (parte.cambio.signum() == 0) continue
            when (clasificar(operacion)) {
                Clase.INTERCAMBIO, Clase.COMISION -> partesDeIntercambio += parte
                Clase.DEPOSITO -> operaciones += individual(parte, esRecompensa = false)
                Clase.RETIRO -> operaciones += individual(parte, esRecompensa = false)
                Clase.RECOMPENSA -> operaciones += individual(parte, esRecompensa = true)
                Clase.INTERNA -> Unit
                Clase.DESCONOCIDA -> ignoradas += "Fila ${fila.numero}: operación de Binance no reconocida '$operacion'"
            }
        }

        partesDeIntercambio.groupBy { it.hora to it.cuenta }.forEach { (clave, partes) ->
            agrupar(clave.first, clave.second, partes)?.let(operaciones::add)
                ?: run { ignoradas += "Filas ${partes.map { it.fila }}: intercambio incompleto en ${clave.first}" }
        }
        return LecturaExportacion(operaciones.sortedBy { it.fecha }, ignoradas)
    }

    private fun individual(parte: Parte, esRecompensa: Boolean): OperacionExchange {
        val movimiento = Movimiento(parte.activo, parte.cambio.abs())
        return OperacionExchange(
            idExterno = "${parte.hora}|${parte.cuenta}|${parte.operacion}|${parte.activo}|${parte.cambio.toPlainString()}",
            fecha = aInstante(parte.hora, parte.fila),
            entrada = movimiento.takeIf { parte.cambio.signum() > 0 },
            salida = movimiento.takeIf { parte.cambio.signum() < 0 },
            comision = null,
            esRecompensa = esRecompensa,
            descripcion = "Binance: ${parte.operacion}",
        )
    }

    private fun agrupar(hora: String, cuenta: String, partes: List<Parte>): OperacionExchange? {
        val (comisiones, legs) = partes.partition { clasificar(it.operacion) == Clase.COMISION }
        val netos = legs.groupBy { it.activo }.mapValues { (_, p) -> p.fold(BigDecimal.ZERO) { acc, x -> acc + x.cambio } }
        val entrada = netos.entries.filter { it.value.signum() > 0 }.maxByOrNull { it.value }
        val salida = netos.entries.filter { it.value.signum() < 0 }.minByOrNull { it.value }
        if (entrada == null || salida == null) return null
        val comision = comisiones.groupBy { it.activo }
            .map { (activo, p) -> Movimiento(activo, p.fold(BigDecimal.ZERO) { acc, x -> acc + x.cambio.abs() }) }
            .firstOrNull()
        return OperacionExchange(
            idExterno = "$hora|$cuenta|intercambio",
            fecha = aInstante(hora, partes.first().fila),
            entrada = Movimiento(entrada.key, entrada.value),
            salida = Movimiento(salida.key, salida.value.abs()),
            comision = comision,
            esRecompensa = false,
            descripcion = "Binance: ${legs.map { it.operacion }.distinct().joinToString(" / ")}",
        )
    }

    private data class Parte(
        val hora: String,
        val cuenta: String,
        val operacion: String,
        val activo: String,
        val cambio: BigDecimal,
        val fila: Int,
    )

    private enum class Clase { INTERCAMBIO, COMISION, DEPOSITO, RETIRO, RECOMPENSA, INTERNA, DESCONOCIDA }

    private fun clasificar(operacion: String): Clase {
        val op = operacion.trim().lowercase()
        return when {
            op in COMISIONES -> Clase.COMISION
            op in INTERCAMBIOS || op.startsWith("transaction ") -> Clase.INTERCAMBIO
            op == "deposit" || op == "fiat deposit" -> Clase.DEPOSITO
            op == "withdraw" || op == "fiat withdraw" || op == "fiat withdrawal" -> Clase.RETIRO
            RECOMPENSAS.any { op.contains(it) } -> Clase.RECOMPENSA
            INTERNAS.any { op.contains(it) } -> Clase.INTERNA
            else -> Clase.DESCONOCIDA
        }
    }

    private companion object {
        val COMISIONES = setOf("fee", "transaction fee")
        val INTERCAMBIOS = setOf(
            "buy", "sell", "binance convert", "large otc trading", "small assets exchange bnb",
            "auto-invest transaction", "buy crypto", "p2p trading",
        )
        val RECOMPENSAS = listOf("interest", "reward", "distribution", "airdrop", "cashback", "staking rewards", "referral")
        val INTERNAS = listOf(
            "transfer between", "subscription", "redemption", "transfer_in", "transfer_out", "transfer in", "transfer out",
            "staking purchase", "pos savings purchase", "pos savings redemption", "main and funding",
        )
    }
}
