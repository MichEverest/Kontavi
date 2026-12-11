package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.Movimiento
import com.kontavi.dominio.modelo.OrigenTransaccion
import com.kontavi.dominio.modelo.ParametrosFiscales
import com.kontavi.dominio.modelo.PrecioHistorico
import com.kontavi.dominio.modelo.TipoTransaccion
import com.kontavi.dominio.modelo.Transaccion
import com.kontavi.dominio.modelo.TransaccionCadena
import com.kontavi.dominio.modelo.TransaccionValorada
import com.kontavi.dominio.modelo.Trm
import com.kontavi.dominio.modelo.Wallet
import com.kontavi.dominio.puertos.salida.ClienteBlockchainSolana
import com.kontavi.dominio.puertos.salida.ClienteProveedorPrecios
import com.kontavi.dominio.puertos.salida.ClienteTRM
import com.kontavi.dominio.puertos.salida.RepositorioPrecios
import com.kontavi.dominio.puertos.salida.RepositorioTransacciones
import com.kontavi.dominio.puertos.salida.RepositorioTrm
import com.kontavi.dominio.puertos.salida.RepositorioWallets
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

fun d(valor: String) = BigDecimal(valor)

fun t(iso: String): Instant = Instant.parse(iso)

fun mov(activo: String, cantidad: String) = Movimiento(activo, d(cantidad))

fun tx(
    tipo: TipoTransaccion,
    fecha: String,
    entrada: Movimiento? = null,
    salida: Movimiento? = null,
    comision: Movimiento? = null,
    id: String = UUID.randomUUID().toString(),
) = Transaccion(
    usuarioId = "u1", origen = OrigenTransaccion.BINANCE, idExterno = id, fecha = t(fecha), tipo = tipo,
    entrada = entrada, salida = salida, comision = comision,
)

fun valorada(transaccion: Transaccion, valorCop: String?, comisionCop: String? = null) =
    TransaccionValorada(transaccion, valorCop?.let(::d), comisionCop?.let(::d), d("4000"))

fun compra(fecha: String, activo: String, cantidad: String, costoCop: String, comisionCop: String? = null) =
    valorada(tx(TipoTransaccion.COMPRA, fecha, entrada = mov(activo, cantidad), salida = mov("COP", costoCop)), costoCop, comisionCop)

fun venta(fecha: String, activo: String, cantidad: String, ingresoCop: String, comisionCop: String? = null) =
    valorada(tx(TipoTransaccion.VENTA, fecha, entrada = mov("COP", ingresoCop), salida = mov(activo, cantidad)), ingresoCop, comisionCop)

fun parametros(anio: Int = 2025) = ParametrosFiscales(
    anio = anio,
    uvt = d("49799"),
    aniosTenenciaGananciaOcasional = 2,
    tarifaGananciaOcasional = d("0.15"),
    topeIngresosBrutosUvt = d("1400"),
    topePatrimonioBrutoUvt = d("4500"),
    topeMovimientosUvt = d("1400"),
)

class TransaccionesEnMemoria : RepositorioTransacciones {
    val guardadas = mutableListOf<Transaccion>()

    override fun guardarNuevas(transacciones: List<Transaccion>): Int {
        val nuevas = transacciones
            .distinctBy { Triple(it.usuarioId, it.origen, it.idExterno) }
            .filter { n -> guardadas.none { it.usuarioId == n.usuarioId && it.origen == n.origen && it.idExterno == n.idExterno } }
        guardadas += nuevas
        return nuevas.size
    }

    override fun listar(usuarioId: String, desde: Instant?, hasta: Instant?) = guardadas
        .filter { it.usuarioId == usuarioId && (desde == null || !it.fecha.isBefore(desde)) && (hasta == null || it.fecha.isBefore(hasta)) }
        .sortedBy { it.fecha }

    override fun eliminarPorWallet(walletId: UUID) {
        guardadas.removeIf { it.walletId == walletId }
    }
}

class WalletsEnMemoria : RepositorioWallets {
    private val wallets = mutableMapOf<UUID, Wallet>()

    override fun guardar(wallet: Wallet) = wallet.also { wallets[it.id] = it }

    override fun buscar(usuarioId: String, id: UUID) = wallets[id]?.takeIf { it.usuarioId == usuarioId }

    override fun buscarPorDireccion(usuarioId: String, direccion: String) =
        wallets.values.firstOrNull { it.usuarioId == usuarioId && it.direccion == direccion }

    override fun listar(usuarioId: String) = wallets.values.filter { it.usuarioId == usuarioId }

    override fun eliminar(id: UUID) {
        wallets.remove(id)
    }
}

class PreciosEnMemoria : RepositorioPrecios {
    val precios = mutableListOf<PrecioHistorico>()

    override fun buscarMasCercano(activo: String, instante: Instant, tolerancia: Duration) = precios
        .filter { it.activo == activo && Duration.between(it.instante, instante).abs() <= tolerancia }
        .minByOrNull { Duration.between(it.instante, instante).abs() }

    override fun guardarTodos(precios: List<PrecioHistorico>) {
        this.precios += precios
    }
}

class TrmEnMemoria : RepositorioTrm {
    val trms = mutableMapOf<LocalDate, Trm>()

    override fun buscar(fecha: LocalDate) = trms[fecha]

    override fun guardarTodas(trms: List<Trm>) {
        trms.forEach { this.trms[it.fecha] = it }
    }
}

class ProveedorPreciosFijo(private val precioUsd: Map<String, String>) : ClienteProveedorPrecios {
    var llamadas = 0

    override fun soporta(activo: String) = activo in precioUsd

    override fun obtenerPrecios(activo: String, desde: Instant, hasta: Instant): List<PrecioHistorico> {
        llamadas++
        return generateSequence(desde) { it.plus(Duration.ofHours(1)) }
            .takeWhile { !it.isAfter(hasta) }
            .map { PrecioHistorico(activo, it, d(precioUsd.getValue(activo)), "prueba") }
            .toList()
    }
}

class ClienteTrmFijo(private val valor: String?) : ClienteTRM {
    var llamadas = 0

    override fun obtenerTrm(desde: LocalDate, hasta: LocalDate): List<Trm> {
        llamadas++
        if (valor == null) throw RuntimeException("TRM caída")
        return generateSequence(desde) { it.plusDays(1) }.takeWhile { !it.isAfter(hasta) }.map { Trm(it, d(valor)) }.toList()
    }
}

class SolanaFijo(var historial: List<TransaccionCadena> = emptyList()) : ClienteBlockchainSolana {
    var ultimaHastaFirma: String? = null

    override fun obtenerTransacciones(direccion: String, hastaFirma: String?): List<TransaccionCadena> {
        ultimaHastaFirma = hastaFirma
        return historial
    }
}
