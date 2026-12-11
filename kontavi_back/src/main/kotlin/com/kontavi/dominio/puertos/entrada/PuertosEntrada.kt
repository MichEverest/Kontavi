package com.kontavi.dominio.puertos.entrada

import com.kontavi.dominio.modelo.DocumentoExportado
import com.kontavi.dominio.modelo.FormatoExportacion
import com.kontavi.dominio.modelo.MetodoCosteo
import com.kontavi.dominio.modelo.ReporteFiscal
import com.kontavi.dominio.modelo.ResultadoImportacion
import com.kontavi.dominio.modelo.Transaccion
import com.kontavi.dominio.modelo.Wallet
import com.kontavi.dominio.puertos.salida.Exchange
import java.io.InputStream
import java.util.UUID

interface GestionarWalletsUseCase {
    fun registrar(usuarioId: String, direccion: String, alias: String?): Wallet

    fun listar(usuarioId: String): List<Wallet>

    fun eliminar(usuarioId: String, walletId: UUID)
}

interface ImportarWalletUseCase {
    fun sincronizar(usuarioId: String, walletId: UUID): ResultadoImportacion
}

interface ImportarExchangeUseCase {
    fun importar(usuarioId: String, exchange: Exchange, contenido: InputStream): ResultadoImportacion
}

interface ConsultarTransaccionesUseCase {
    fun listar(usuarioId: String, anio: Int?): List<Transaccion>
}

interface GenerarReporteUseCase {
    fun generar(usuarioId: String, anio: Int, metodo: MetodoCosteo = MetodoCosteo.PROMEDIO_PONDERADO): ReporteFiscal
}

interface ExportarReporteUseCase {
    fun exportar(usuarioId: String, anio: Int, metodo: MetodoCosteo, formato: FormatoExportacion): DocumentoExportado
}
