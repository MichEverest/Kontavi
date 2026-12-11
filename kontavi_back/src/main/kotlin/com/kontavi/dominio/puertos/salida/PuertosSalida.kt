package com.kontavi.dominio.puertos.salida

import com.kontavi.dominio.modelo.DocumentoExportado
import com.kontavi.dominio.modelo.FormatoExportacion
import com.kontavi.dominio.modelo.Movimiento
import com.kontavi.dominio.modelo.ParametrosFiscales
import com.kontavi.dominio.modelo.PrecioHistorico
import com.kontavi.dominio.modelo.ReporteFiscal
import com.kontavi.dominio.modelo.Transaccion
import com.kontavi.dominio.modelo.TransaccionCadena
import com.kontavi.dominio.modelo.Trm
import com.kontavi.dominio.modelo.Wallet
import java.io.InputStream
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

interface RepositorioTransacciones {
    fun guardarNuevas(transacciones: List<Transaccion>): Int

    fun listar(usuarioId: String, desde: Instant? = null, hasta: Instant? = null): List<Transaccion>

    fun eliminarPorWallet(walletId: UUID)
}

interface RepositorioWallets {
    fun guardar(wallet: Wallet): Wallet

    fun buscar(usuarioId: String, id: UUID): Wallet?

    fun buscarPorDireccion(usuarioId: String, direccion: String): Wallet?

    fun listar(usuarioId: String): List<Wallet>

    fun eliminar(id: UUID)
}

interface RepositorioPrecios {
    fun buscarMasCercano(activo: String, instante: Instant, tolerancia: Duration): PrecioHistorico?

    fun guardarTodos(precios: List<PrecioHistorico>)
}

interface RepositorioTrm {
    fun buscar(fecha: LocalDate): Trm?

    fun guardarTodas(trms: List<Trm>)
}

interface ClienteProveedorPrecios {
    fun soporta(activo: String): Boolean

    fun obtenerPrecios(activo: String, desde: Instant, hasta: Instant): List<PrecioHistorico>
}

interface ClienteTRM {
    fun obtenerTrm(desde: LocalDate, hasta: LocalDate): List<Trm>
}

interface ClienteBlockchainSolana {
    fun obtenerTransacciones(direccion: String, hastaFirma: String?): List<TransaccionCadena>
}

enum class Exchange { BINANCE, BITSO }

data class OperacionExchange(
    val idExterno: String,
    val fecha: Instant,
    val entrada: Movimiento?,
    val salida: Movimiento?,
    val comision: Movimiento?,
    val esRecompensa: Boolean,
    val descripcion: String,
)

data class LecturaExportacion(val operaciones: List<OperacionExchange>, val filasIgnoradas: List<String>)

interface LectorExportacionExchange {
    val exchange: Exchange

    fun leer(contenido: InputStream): LecturaExportacion
}

interface ExportadorReporte {
    val formato: FormatoExportacion

    fun exportar(reporte: ReporteFiscal): DocumentoExportado
}

fun interface ProveedorParametrosFiscales {
    fun obtener(anio: Int): ParametrosFiscales
}
