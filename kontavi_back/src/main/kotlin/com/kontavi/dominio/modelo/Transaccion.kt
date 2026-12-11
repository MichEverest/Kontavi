package com.kontavi.dominio.modelo

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class Movimiento(val activo: String, val cantidad: BigDecimal) {
    init {
        require(activo.isNotBlank()) { "El activo de un movimiento no puede estar vacío" }
        require(cantidad.signum() > 0) { "La cantidad de un movimiento debe ser positiva: $cantidad $activo" }
    }

    val esFiat: Boolean get() = Activos.esFiat(activo)
}

enum class TipoTransaccion {
    COMPRA,
    VENTA,
    PERMUTA,
    DEPOSITO,
    RETIRO,
    RECOMPENSA,
}

enum class OrigenTransaccion { WALLET_SOLANA, BINANCE, BITSO }

data class Transaccion(
    val id: UUID = UUID.randomUUID(),
    val usuarioId: String,
    val origen: OrigenTransaccion,

    val idExterno: String,
    val fecha: Instant,
    val tipo: TipoTransaccion,
    val entrada: Movimiento?,
    val salida: Movimiento?,
    val comision: Movimiento? = null,
    val walletId: UUID? = null,
    val descripcion: String? = null,
) {
    init {
        when (tipo) {
            TipoTransaccion.COMPRA -> require(entrada != null && salida != null && salida.esFiat && !entrada.esFiat) {
                "Una COMPRA entrega fiat y recibe cripto"
            }
            TipoTransaccion.VENTA -> require(entrada != null && salida != null && entrada.esFiat && !salida.esFiat) {
                "Una VENTA entrega cripto y recibe fiat"
            }
            TipoTransaccion.PERMUTA -> require(entrada != null && salida != null && !entrada.esFiat && !salida.esFiat) {
                "Una PERMUTA entrega y recibe cripto"
            }
            TipoTransaccion.DEPOSITO, TipoTransaccion.RECOMPENSA -> require(entrada != null && salida == null) {
                "$tipo solo tiene entrada"
            }
            TipoTransaccion.RETIRO -> require(salida != null && entrada == null) { "Un RETIRO solo tiene salida" }
        }
    }

    companion object {
        fun clasificar(entrada: Movimiento?, salida: Movimiento?, esRecompensa: Boolean = false): TipoTransaccion? = when {
            entrada != null && salida != null -> when {
                entrada.esFiat && salida.esFiat -> null
                salida.esFiat -> TipoTransaccion.COMPRA
                entrada.esFiat -> TipoTransaccion.VENTA
                else -> TipoTransaccion.PERMUTA
            }
            entrada != null && entrada.esFiat -> null
            entrada != null -> if (esRecompensa) TipoTransaccion.RECOMPENSA else TipoTransaccion.DEPOSITO
            salida != null && salida.esFiat -> null
            salida != null -> TipoTransaccion.RETIRO
            else -> null
        }
    }
}

object Activos {
    private val FIAT = setOf("COP", "USD", "MXN", "EUR", "BRL", "ARS")

    private val ALIAS = mapOf("WSOL" to "SOL", "XBT" to "BTC")

    fun esFiat(activo: String) = activo.uppercase() in FIAT

    fun normalizar(simbolo: String): String {
        val limpio = simbolo.trim().uppercase()
        return ALIAS[limpio] ?: limpio
    }
}
