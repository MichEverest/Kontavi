package com.kontavi.dominio.modelo

import java.time.Instant
import java.util.UUID

enum class Red { SOLANA }

data class Wallet(
    val id: UUID = UUID.randomUUID(),
    val usuarioId: String,
    val red: Red,
    val direccion: String,
    val alias: String?,
    val creadaEn: Instant,
    val ultimaSincronizacion: Instant? = null,

    val ultimaFirma: String? = null,
) {
    companion object {
        private val BASE58_SOLANA = Regex("^[1-9A-HJ-NP-Za-km-z]{32,44}$")

        fun direccionSolanaValida(direccion: String) = BASE58_SOLANA.matches(direccion)
    }
}

data class TransaccionCadena(
    val firma: String,
    val fecha: Instant,

    val cambios: Map<String, java.math.BigDecimal>,

    val comisionSol: java.math.BigDecimal?,
    val descripcion: String?,
)

data class ResultadoImportacion(
    val leidas: Int,
    val nuevas: Int,
    val duplicadas: Int,
    val descartadas: Int,
    val advertencias: List<String>,
)
