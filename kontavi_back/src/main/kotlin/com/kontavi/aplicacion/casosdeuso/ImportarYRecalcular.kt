package com.kontavi.aplicacion.casosdeuso

import com.kontavi.dominio.modelo.ReporteFiscal
import com.kontavi.dominio.modelo.ResultadoImportacion
import com.kontavi.dominio.puertos.entrada.GenerarReporteUseCase
import com.kontavi.dominio.puertos.entrada.ImportarExchangeUseCase
import com.kontavi.dominio.puertos.entrada.ImportarWalletUseCase
import com.kontavi.dominio.puertos.salida.Exchange
import java.io.InputStream
import java.time.Clock
import java.time.ZoneId
import java.util.UUID

data class ResultadoImportacionYReporte(
    val importacion: ResultadoImportacion,

    val reporteAnioActual: ReporteFiscal?,
    val errorRecalculo: String? = null,
)

abstract class ImportarYRecalcular(
    private val generarReporte: GenerarReporteUseCase,
    private val reloj: Clock,
    private val zona: ZoneId,
) {
    protected fun recalcular(usuarioId: String, importacion: ResultadoImportacion): ResultadoImportacionYReporte {
        if (importacion.nuevas == 0) return ResultadoImportacionYReporte(importacion, null)
        val anio = reloj.instant().atZone(zona).year
        return try {
            ResultadoImportacionYReporte(importacion, generarReporte.generar(usuarioId, anio))
        } catch (e: RuntimeException) {
            ResultadoImportacionYReporte(importacion, null, "Importación guardada, pero no se pudo recalcular el reporte: ${e.message}")
        }
    }
}

class ImportarWalletYRecalcularReporte(
    private val importarWallet: ImportarWalletUseCase,
    generarReporte: GenerarReporteUseCase,
    reloj: Clock,
    zona: ZoneId,
) : ImportarYRecalcular(generarReporte, reloj, zona) {
    fun ejecutar(usuarioId: String, walletId: UUID): ResultadoImportacionYReporte =
        recalcular(usuarioId, importarWallet.sincronizar(usuarioId, walletId))
}

class ImportarExchangeYRecalcularReporte(
    private val importarExchange: ImportarExchangeUseCase,
    generarReporte: GenerarReporteUseCase,
    reloj: Clock,
    zona: ZoneId,
) : ImportarYRecalcular(generarReporte, reloj, zona) {
    fun ejecutar(usuarioId: String, exchange: Exchange, contenido: InputStream): ResultadoImportacionYReporte =
        recalcular(usuarioId, importarExchange.importar(usuarioId, exchange, contenido))
}
