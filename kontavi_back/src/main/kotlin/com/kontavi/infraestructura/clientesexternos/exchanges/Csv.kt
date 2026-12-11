package com.kontavi.infraestructura.clientesexternos.exchanges

import com.kontavi.dominio.modelo.DatosInvalidos
import java.io.InputStream
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

class FilaCsv(val numero: Int, private val columnas: Map<String, Int>, private val valores: List<String>) {
    fun texto(vararg nombres: String): String? = nombres.firstNotNullOfOrNull { nombre ->
        columnas[normalizarColumna(nombre)]?.let { valores.getOrNull(it)?.trim() }?.takeIf { it.isNotEmpty() }
    }

    fun requerido(vararg nombres: String): String =
        texto(*nombres) ?: throw DatosInvalidos("Fila $numero: falta la columna ${nombres.first()}")

    fun decimal(vararg nombres: String): BigDecimal? = texto(*nombres)?.let { aDecimal(it, numero) }

    override fun toString() = valores.joinToString(",")
}

data class Csv(val columnas: Set<String>, val filas: List<FilaCsv>) {
    fun tieneColumnas(vararg nombres: String) = nombres.all { normalizarColumna(it) in columnas }
}

object LectorCsv {
    fun leer(contenido: InputStream): Csv {
        val texto = contenido.bufferedReader(Charsets.UTF_8).readText().removePrefix("﻿")
        val registros = separarRegistros(texto).filter { r -> r.any { it.isNotBlank() } }
        if (registros.isEmpty()) throw DatosInvalidos("El archivo está vacío")
        val encabezado = registros.first().map(::normalizarColumna)
        val indice = encabezado.withIndex().associate { it.value to it.index }
        val filas = registros.drop(1).mapIndexed { i, valores -> FilaCsv(i + 2, indice, valores) }
        return Csv(indice.keys, filas)
    }

    private fun separarRegistros(texto: String): List<List<String>> {
        val registros = mutableListOf<List<String>>()
        var campos = mutableListOf<String>()
        val campo = StringBuilder()
        var entreComillas = false
        var i = 0
        while (i < texto.length) {
            val c = texto[i]
            when {
                entreComillas && c == '"' && texto.getOrNull(i + 1) == '"' -> { campo.append('"'); i++ }
                c == '"' -> entreComillas = !entreComillas
                !entreComillas && c == ',' -> { campos += campo.toString(); campo.clear() }
                !entreComillas && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && texto.getOrNull(i + 1) == '\n') i++
                    campos += campo.toString(); campo.clear()
                    registros += campos; campos = mutableListOf()
                }
                else -> campo.append(c)
            }
            i++
        }
        if (campo.isNotEmpty() || campos.isNotEmpty()) { campos += campo.toString(); registros += campos }
        return registros
    }
}

internal fun normalizarColumna(nombre: String) = nombre.trim().lowercase().replace(Regex("[\\s_\\-()]"), "")

internal fun aDecimal(valor: String, fila: Int): BigDecimal = try {
    BigDecimal(valor.replace(",", "").replace(" ", ""))
} catch (e: NumberFormatException) {
    throw DatosInvalidos("Fila $fila: '$valor' no es un número válido")
}

private val FORMATOS_LOCALES = listOf(
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
    DateTimeFormatter.ofPattern("yy-MM-dd HH:mm:ss"),
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
    DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
)
private val FORMATOS_CON_ZONA = listOf(
    DateTimeFormatter.ISO_OFFSET_DATE_TIME,
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZ"),
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ"),
)

internal fun aInstante(valor: String, fila: Int): Instant {
    val limpio = valor.trim()
    limpio.toLongOrNull()?.let { return if (it > 10_000_000_000) Instant.ofEpochMilli(it) else Instant.ofEpochSecond(it) }
    FORMATOS_CON_ZONA.forEach { f -> try { return OffsetDateTime.parse(limpio, f).toInstant() } catch (e: DateTimeParseException) {} }
    try { return Instant.parse(limpio) } catch (e: DateTimeParseException) {}
    FORMATOS_LOCALES.forEach { f -> try { return LocalDateTime.parse(limpio, f).toInstant(ZoneOffset.UTC) } catch (e: DateTimeParseException) {} }
    throw DatosInvalidos("Fila $fila: fecha no reconocida '$valor'")
}
