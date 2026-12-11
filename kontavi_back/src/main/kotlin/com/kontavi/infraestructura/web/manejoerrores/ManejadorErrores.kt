package com.kontavi.infraestructura.web.manejoerrores

import com.kontavi.dominio.modelo.Conflicto
import com.kontavi.dominio.modelo.DatosInvalidos
import com.kontavi.dominio.modelo.RecursoNoEncontrado
import com.kontavi.dominio.modelo.ServicioExternoNoDisponible
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.multipart.MaxUploadSizeExceededException

@RestControllerAdvice
class ManejadorErrores {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(RecursoNoEncontrado::class)
    fun noEncontrado(e: RecursoNoEncontrado) = problema(HttpStatus.NOT_FOUND, "No encontrado", e.message)

    @ExceptionHandler(DatosInvalidos::class, IllegalArgumentException::class)
    fun invalido(e: RuntimeException) = problema(HttpStatus.BAD_REQUEST, "Datos inválidos", e.message)

    @ExceptionHandler(Conflicto::class)
    fun conflicto(e: Conflicto) = problema(HttpStatus.CONFLICT, "Conflicto", e.message)

    @ExceptionHandler(ServicioExternoNoDisponible::class)
    fun externo(e: ServicioExternoNoDisponible): ProblemDetail {
        log.warn("Fallo de servicio externo", e)
        return problema(HttpStatus.BAD_GATEWAY, "Servicio externo no disponible", e.message)
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun validacion(e: MethodArgumentNotValidException) = problema(
        HttpStatus.BAD_REQUEST, "Datos inválidos",
        e.bindingResult.fieldErrors.joinToString("; ") { "${it.field}: ${it.defaultMessage}" },
    )

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun tipo(e: MethodArgumentTypeMismatchException) =
        problema(HttpStatus.BAD_REQUEST, "Datos inválidos", "Valor no válido para '${e.name}': ${e.value}")

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun tamano(e: MaxUploadSizeExceededException) = problema(HttpStatus.PAYLOAD_TOO_LARGE, "Archivo demasiado grande", e.message)

    @ExceptionHandler(Exception::class)
    fun inesperado(e: Exception): ProblemDetail {
        log.error("Error no controlado", e)
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno", "Ocurrió un error inesperado")
    }

    private fun problema(estado: HttpStatus, titulo: String, detalle: String?) =
        ProblemDetail.forStatusAndDetail(estado, detalle ?: titulo).apply { title = titulo }
}
