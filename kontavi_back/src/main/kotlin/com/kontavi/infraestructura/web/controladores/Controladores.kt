package com.kontavi.infraestructura.web.controladores

import com.kontavi.aplicacion.casosdeuso.ImportarExchangeYRecalcularReporte
import com.kontavi.aplicacion.casosdeuso.ImportarWalletYRecalcularReporte
import com.kontavi.dominio.modelo.DatosInvalidos
import com.kontavi.dominio.modelo.FormatoExportacion
import com.kontavi.dominio.modelo.MetodoCosteo
import com.kontavi.dominio.puertos.entrada.ConsultarTransaccionesUseCase
import com.kontavi.dominio.puertos.entrada.ExportarReporteUseCase
import com.kontavi.dominio.puertos.entrada.GenerarReporteUseCase
import com.kontavi.dominio.puertos.entrada.GestionarWalletsUseCase
import com.kontavi.dominio.puertos.salida.Exchange
import com.kontavi.infraestructura.web.dto.RegistrarWalletPeticion
import com.kontavi.infraestructura.web.dto.ReporteDto
import com.kontavi.infraestructura.web.dto.ResultadoImportacionDto
import com.kontavi.infraestructura.web.dto.TransaccionDto
import com.kontavi.infraestructura.web.dto.WalletDto
import com.kontavi.infraestructura.web.dto.aDto
import jakarta.validation.Valid
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.util.UUID

const val CABECERA_USUARIO = "X-Usuario-Id"
const val USUARIO_POR_DEFECTO = "local"

@RestController
@RequestMapping("/api/wallets")
class ControladorWallets(
    private val wallets: GestionarWalletsUseCase,
    private val importarYRecalcular: ImportarWalletYRecalcularReporte,
) {
    @GetMapping
    fun listar(@RequestHeader(CABECERA_USUARIO, defaultValue = USUARIO_POR_DEFECTO) usuario: String): List<WalletDto> =
        wallets.listar(usuario).map { it.aDto() }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun registrar(
        @RequestHeader(CABECERA_USUARIO, defaultValue = USUARIO_POR_DEFECTO) usuario: String,
        @Valid @RequestBody peticion: RegistrarWalletPeticion,
    ): WalletDto = wallets.registrar(usuario, peticion.direccion, peticion.alias).aDto()

    @PostMapping("/{id}/sincronizar")
    fun sincronizar(
        @RequestHeader(CABECERA_USUARIO, defaultValue = USUARIO_POR_DEFECTO) usuario: String,
        @PathVariable id: UUID,
    ): ResultadoImportacionDto = importarYRecalcular.ejecutar(usuario, id).aDto()

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun eliminar(@RequestHeader(CABECERA_USUARIO, defaultValue = USUARIO_POR_DEFECTO) usuario: String, @PathVariable id: UUID) =
        wallets.eliminar(usuario, id)
}

@RestController
@RequestMapping("/api/importaciones")
class ControladorImportaciones(private val importarYRecalcular: ImportarExchangeYRecalcularReporte) {
    @PostMapping("/{exchange}", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun importar(
        @RequestHeader(CABECERA_USUARIO, defaultValue = USUARIO_POR_DEFECTO) usuario: String,
        @PathVariable exchange: String,
        @RequestPart("archivo") archivo: MultipartFile,
    ): ResultadoImportacionDto {
        val destino = Exchange.entries.firstOrNull { it.name.equals(exchange, ignoreCase = true) }
            ?: throw DatosInvalidos("Exchange no soportado: $exchange. Opciones: ${Exchange.entries.joinToString()}")
        if (archivo.isEmpty) throw DatosInvalidos("El archivo está vacío")
        return archivo.inputStream.use { importarYRecalcular.ejecutar(usuario, destino, it).aDto() }
    }
}

@RestController
@RequestMapping("/api/transacciones")
class ControladorTransacciones(private val transacciones: ConsultarTransaccionesUseCase) {
    @GetMapping
    fun listar(
        @RequestHeader(CABECERA_USUARIO, defaultValue = USUARIO_POR_DEFECTO) usuario: String,
        @RequestParam(required = false) anio: Int?,
    ): List<TransaccionDto> = transacciones.listar(usuario, anio).map { it.aDto() }
}

@RestController
@RequestMapping("/api/reportes")
class ControladorReportes(
    private val generar: GenerarReporteUseCase,
    private val exportar: ExportarReporteUseCase,
) {
    @GetMapping("/{anio}")
    fun reporte(
        @RequestHeader(CABECERA_USUARIO, defaultValue = USUARIO_POR_DEFECTO) usuario: String,
        @PathVariable anio: Int,
        @RequestParam(defaultValue = "PROMEDIO_PONDERADO") metodo: MetodoCosteo,
    ): ReporteDto = generar.generar(usuario, anio, metodo).aDto()

    @GetMapping("/{anio}/exportar")
    fun exportar(
        @RequestHeader(CABECERA_USUARIO, defaultValue = USUARIO_POR_DEFECTO) usuario: String,
        @PathVariable anio: Int,
        @RequestParam(defaultValue = "PROMEDIO_PONDERADO") metodo: MetodoCosteo,
        @RequestParam(defaultValue = "PDF") formato: FormatoExportacion,
    ): ResponseEntity<ByteArray> {
        val documento = exportar.exportar(usuario, anio, metodo, formato)
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(documento.formato.tipoContenido))
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(documento.nombreArchivo).build().toString())
            .body(documento.contenido)
    }
}
