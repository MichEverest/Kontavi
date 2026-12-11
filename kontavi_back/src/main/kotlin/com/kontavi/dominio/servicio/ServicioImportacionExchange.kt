package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.DatosInvalidos
import com.kontavi.dominio.modelo.OrigenTransaccion
import com.kontavi.dominio.modelo.ResultadoImportacion
import com.kontavi.dominio.modelo.Transaccion
import com.kontavi.dominio.puertos.entrada.ConsultarTransaccionesUseCase
import com.kontavi.dominio.puertos.entrada.ImportarExchangeUseCase
import com.kontavi.dominio.puertos.salida.Exchange
import com.kontavi.dominio.puertos.salida.LectorExportacionExchange
import com.kontavi.dominio.puertos.salida.RepositorioTransacciones
import java.io.InputStream
import java.time.LocalDate
import java.time.ZoneId

class ServicioImportacionExchange(
    private val lectores: List<LectorExportacionExchange>,
    private val repositorioTransacciones: RepositorioTransacciones,
) : ImportarExchangeUseCase {
    override fun importar(usuarioId: String, exchange: Exchange, contenido: InputStream): ResultadoImportacion {
        val lector = lectores.firstOrNull { it.exchange == exchange }
            ?: throw DatosInvalidos("No hay lector para el exchange $exchange")
        val lectura = lector.leer(contenido)
        val origen = OrigenTransaccion.valueOf(exchange.name)

        val descartadas = mutableListOf<String>()
        val transacciones = lectura.operaciones.mapNotNull { op ->
            val tipo = Transaccion.clasificar(op.entrada, op.salida, op.esRecompensa)
            if (tipo == null) {
                descartadas += "${op.idExterno}: ${op.descripcion} (movimiento solo de fiat, fuera del cálculo)"
                null
            } else {
                Transaccion(
                    usuarioId = usuarioId, origen = origen, idExterno = op.idExterno, fecha = op.fecha, tipo = tipo,
                    entrada = op.entrada, salida = op.salida, comision = op.comision, descripcion = op.descripcion,
                )
            }
        }
        val nuevas = repositorioTransacciones.guardarNuevas(transacciones)
        return ResultadoImportacion(
            leidas = lectura.operaciones.size + lectura.filasIgnoradas.size,
            nuevas = nuevas,
            duplicadas = transacciones.size - nuevas,
            descartadas = descartadas.size + lectura.filasIgnoradas.size,
            advertencias = (lectura.filasIgnoradas + descartadas).take(30),
        )
    }
}

class ServicioTransacciones(
    private val repositorioTransacciones: RepositorioTransacciones,
    private val zona: ZoneId = ClasificadorFiscal.ZONA_COLOMBIA,
) : ConsultarTransaccionesUseCase {
    override fun listar(usuarioId: String, anio: Int?): List<Transaccion> {
        if (anio == null) return repositorioTransacciones.listar(usuarioId)
        val desde = LocalDate.of(anio, 1, 1).atStartOfDay(zona).toInstant()
        val hasta = LocalDate.of(anio + 1, 1, 1).atStartOfDay(zona).toInstant()
        return repositorioTransacciones.listar(usuarioId, desde, hasta)
    }
}
