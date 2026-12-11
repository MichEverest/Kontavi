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

class LectorBitso : LectorExportacionExchange {
    override val exchange = Exchange.BITSO

    override fun leer(contenido: InputStream): LecturaExportacion {
        val csv = LectorCsv.leer(contenido)
        return when {
            csv.tieneColumnas("book", "major", "minor") -> leerOperaciones(csv)
            csv.tieneColumnas("currency", "amount") && (csv.tieneColumnas("type") || csv.tieneColumnas("operation")) -> leerFondeos(csv)
            else -> throw DatosInvalidos(
                "Formato de Bitso no reconocido: se esperaba un archivo de operaciones (book, major, minor) o de fondeos/retiros (type, currency, amount)",
            )
        }
    }

    private fun leerOperaciones(csv: Csv): LecturaExportacion {
        val ignoradas = mutableListOf<String>()
        val operaciones = csv.filas.mapNotNull { fila ->
            val libro = fila.requerido("book").lowercase().split('_')
            if (libro.size != 2) {
                ignoradas += "Fila ${fila.numero}: par desconocido '${fila.texto("book")}'"
                return@mapNotNull null
            }
            val (mayor, menor) = libro.map(Activos::normalizar)
            val lado = fila.requerido("side").lowercase()
            val cantidadMayor = fila.decimal("major")?.abs() ?: BigDecimal.ZERO
            val cantidadMenor = fila.decimal("minor")?.abs() ?: BigDecimal.ZERO
            if (cantidadMayor.signum() == 0 || cantidadMenor.signum() == 0 || lado !in setOf("buy", "sell")) {
                ignoradas += "Fila ${fila.numero}: operación incompleta"
                return@mapNotNull null
            }
            val movMayor = Movimiento(mayor, cantidadMayor)
            val movMenor = Movimiento(menor, cantidadMenor)
            val comision = fila.decimal("fees_amount", "fee_amount", "fee")?.abs()?.takeIf { it.signum() > 0 }?.let { monto ->
                Movimiento(Activos.normalizar(fila.texto("fees_currency", "fee_currency") ?: if (lado == "buy") mayor else menor), monto)
            }
            OperacionExchange(
                idExterno = "trade|" + (fila.texto("tid", "id", "oid") ?: "fila${fila.numero}"),
                fecha = aInstante(fila.requerido("created_at", "datetime", "date"), fila.numero),
                entrada = if (lado == "buy") movMayor else movMenor,
                salida = if (lado == "buy") movMenor else movMayor,
                comision = comision,
                esRecompensa = false,
                descripcion = "Bitso: $lado ${fila.texto("book")}",
            )
        }
        return LecturaExportacion(operaciones.sortedBy { it.fecha }, ignoradas)
    }

    private fun leerFondeos(csv: Csv): LecturaExportacion {
        val ignoradas = mutableListOf<String>()
        val operaciones = csv.filas.mapNotNull { fila ->
            val tipo = fila.requerido("type", "operation").lowercase()
            val activo = Activos.normalizar(fila.requerido("currency"))
            val monto = fila.decimal("amount")?.abs()?.takeIf { it.signum() > 0 } ?: run {
                ignoradas += "Fila ${fila.numero}: monto vacío"
                return@mapNotNull null
            }
            val movimiento = Movimiento(activo, monto)
            val (entrada, salida) = when (tipo) {
                "funding", "deposit", "fondeo", "deposito", "depósito" -> movimiento to null
                "withdrawal", "withdraw", "retiro" -> null to movimiento
                else -> {
                    ignoradas += "Fila ${fila.numero}: tipo '$tipo' no corresponde a fondeo/retiro"
                    return@mapNotNull null
                }
            }
            OperacionExchange(
                idExterno = "$tipo|" + (fila.texto("fid", "wid", "id") ?: "fila${fila.numero}"),
                fecha = aInstante(fila.requerido("created_at", "datetime", "date"), fila.numero),
                entrada = entrada,
                salida = salida,
                comision = fila.decimal("fee")?.abs()?.takeIf { it.signum() > 0 }?.let { Movimiento(activo, it) },
                esRecompensa = false,
                descripcion = "Bitso: $tipo",
            )
        }
        return LecturaExportacion(operaciones.sortedBy { it.fecha }, ignoradas)
    }
}
