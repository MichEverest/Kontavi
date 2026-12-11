package com.kontavi.dominio.modelo

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

data class PrecioHistorico(
    val activo: String,
    val instante: Instant,
    val precioUsd: BigDecimal,
    val fuente: String,
)

data class Trm(val fecha: LocalDate, val copPorUsd: BigDecimal)

data class TransaccionValorada(
    val transaccion: Transaccion,

    val valorCop: BigDecimal?,
    val comisionCop: BigDecimal?,
    val trm: BigDecimal?,
    val advertencias: List<String> = emptyList(),
) {
    val valorada: Boolean get() = valorCop != null
}
