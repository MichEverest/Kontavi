package com.kontavi.dominio.modelo

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

enum class MetodoCosteo {
    PROMEDIO_PONDERADO,
    FIFO,
}

enum class CategoriaFiscal {
    GANANCIA_OCASIONAL,
    RENTA_LIQUIDA_CEDULA_GENERAL,
}

data class GananciaRealizada(
    val transaccionId: UUID,
    val tipo: TipoTransaccion,
    val fecha: Instant,
    val activo: String,
    val cantidad: BigDecimal,

    val ingresoCop: BigDecimal,
    val costoCop: BigDecimal,
    val fechaAdquisicion: Instant,

    val costoConocido: Boolean,
) {
    val gananciaCop: BigDecimal get() = ingresoCop - costoCop
}

data class IngresoRecompensa(
    val transaccionId: UUID,
    val fecha: Instant,
    val activo: String,
    val cantidad: BigDecimal,
    val valorCop: BigDecimal,
)

data class Posicion(val activo: String, val cantidad: BigDecimal, val costoCop: BigDecimal)

data class ResultadoCalculo(
    val metodo: MetodoCosteo,
    val ganancias: List<GananciaRealizada>,
    val recompensas: List<IngresoRecompensa>,
    val posicionesFinales: List<Posicion>,
    val advertencias: List<String>,
)

data class ParametrosFiscales(
    val anio: Int,

    val uvt: BigDecimal,
    val aniosTenenciaGananciaOcasional: Long,
    val tarifaGananciaOcasional: BigDecimal,
    val topeIngresosBrutosUvt: BigDecimal,
    val topePatrimonioBrutoUvt: BigDecimal,
    val topeMovimientosUvt: BigDecimal,
)

data class ResumenCategoria(
    val categoria: CategoriaFiscal,
    val operaciones: Int,
    val ingresosCop: BigDecimal,
    val costosCop: BigDecimal,
    val gananciaNetaCop: BigDecimal,
)

data class EvaluacionUmbral(
    val nombre: String,
    val descripcion: String,
    val topeUvt: BigDecimal,
    val topeCop: BigDecimal,
    val valorCop: BigDecimal,
) {
    val supera: Boolean get() = valorCop > topeCop
}

data class OperacionReporte(
    val ganancia: GananciaRealizada,
    val categoria: CategoriaFiscal,
    val diasTenencia: Long,
)

data class GananciaMensual(val mes: Int, val gananciaCop: BigDecimal)

data class Confianza(val puntaje: Int, val advertencias: List<String>)

data class ReporteFiscal(
    val usuarioId: String,
    val anio: Int,
    val metodo: MetodoCosteo,
    val parametros: ParametrosFiscales,
    val totalMovidoCop: BigDecimal,
    val ingresosBrutosCop: BigDecimal,
    val costosCop: BigDecimal,
    val gananciaNetaCop: BigDecimal,
    val recompensasCop: BigDecimal,
    val categorias: List<ResumenCategoria>,
    val impuestoGananciaOcasionalEstimadoCop: BigDecimal,
    val umbrales: List<EvaluacionUmbral>,
    val posicionesAlCierre: List<Posicion>,
    val patrimonioCriptoCostoFiscalCop: BigDecimal,
    val operaciones: List<OperacionReporte>,
    val gananciaMensual: List<GananciaMensual>,
    val confianza: Confianza,
    val generadoEn: Instant,
)

enum class FormatoExportacion(val extension: String, val tipoContenido: String) {
    PDF("pdf", "application/pdf"),
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
}

data class DocumentoExportado(val nombreArchivo: String, val formato: FormatoExportacion, val contenido: ByteArray)
