package com.kontavi.infraestructura.web.dto

import com.kontavi.aplicacion.casosdeuso.ResultadoImportacionYReporte
import com.kontavi.dominio.modelo.Movimiento
import com.kontavi.dominio.modelo.ReporteFiscal
import com.kontavi.dominio.modelo.Transaccion
import com.kontavi.dominio.modelo.Wallet
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class RegistrarWalletPeticion(
    @field:NotBlank(message = "La dirección es obligatoria")
    @field:Size(max = 64)
    val direccion: String,
    @field:Size(max = 80, message = "El alias admite hasta 80 caracteres")
    val alias: String? = null,
)

data class WalletDto(
    val id: UUID,
    val red: String,
    val direccion: String,
    val alias: String?,
    val creadaEn: Instant,
    val ultimaSincronizacion: Instant?,
)

data class MovimientoDto(val activo: String, val cantidad: BigDecimal)

data class TransaccionDto(
    val id: UUID,
    val origen: String,
    val fecha: Instant,
    val tipo: String,
    val entrada: MovimientoDto?,
    val salida: MovimientoDto?,
    val comision: MovimientoDto?,
    val descripcion: String?,
)

data class ResumenAnualDto(
    val anio: Int,
    val gananciaNetaCop: BigDecimal,
    val ingresosBrutosCop: BigDecimal,
    val confianza: Int,
)

data class ResultadoImportacionDto(
    val leidas: Int,
    val nuevas: Int,
    val duplicadas: Int,
    val descartadas: Int,
    val advertencias: List<String>,
    val resumenAnioActual: ResumenAnualDto?,
    val errorRecalculo: String?,
)

data class CategoriaDto(val categoria: String, val operaciones: Int, val ingresosCop: BigDecimal, val costosCop: BigDecimal, val gananciaNetaCop: BigDecimal)

data class UmbralDto(val nombre: String, val descripcion: String, val topeUvt: BigDecimal, val topeCop: BigDecimal, val valorCop: BigDecimal, val supera: Boolean)

data class OperacionDto(
    val transaccionId: UUID,
    val tipo: String,
    val fecha: Instant,
    val activo: String,
    val cantidad: BigDecimal,
    val ingresoCop: BigDecimal,
    val costoCop: BigDecimal,
    val gananciaCop: BigDecimal,
    val fechaAdquisicion: Instant,
    val diasTenencia: Long,
    val categoria: String,
    val costoConocido: Boolean,
)

data class PosicionDto(val activo: String, val cantidad: BigDecimal, val costoCop: BigDecimal)

data class ParametrosDto(
    val uvt: BigDecimal,
    val aniosTenenciaGananciaOcasional: Long,
    val tarifaGananciaOcasional: BigDecimal,
)

data class ReporteDto(
    val anio: Int,
    val metodo: String,
    val parametros: ParametrosDto,
    val totalMovidoCop: BigDecimal,
    val ingresosBrutosCop: BigDecimal,
    val costosCop: BigDecimal,
    val gananciaNetaCop: BigDecimal,
    val recompensasCop: BigDecimal,
    val categorias: List<CategoriaDto>,
    val impuestoGananciaOcasionalEstimadoCop: BigDecimal,
    val umbrales: List<UmbralDto>,
    val posicionesAlCierre: List<PosicionDto>,
    val patrimonioCriptoCostoFiscalCop: BigDecimal,
    val operaciones: List<OperacionDto>,
    val gananciaMensual: List<BigDecimal>,
    val confianza: Int,
    val advertencias: List<String>,
    val generadoEn: Instant,
)

fun Wallet.aDto() = WalletDto(id, red.name, direccion, alias, creadaEn, ultimaSincronizacion)

private fun Movimiento.aDto() = MovimientoDto(activo, cantidad.stripTrailingZeros())

fun Transaccion.aDto() = TransaccionDto(id, origen.name, fecha, tipo.name, entrada?.aDto(), salida?.aDto(), comision?.aDto(), descripcion)

fun ResultadoImportacionYReporte.aDto() = ResultadoImportacionDto(
    leidas = importacion.leidas,
    nuevas = importacion.nuevas,
    duplicadas = importacion.duplicadas,
    descartadas = importacion.descartadas,
    advertencias = importacion.advertencias,
    resumenAnioActual = reporteAnioActual?.let { ResumenAnualDto(it.anio, it.gananciaNetaCop, it.ingresosBrutosCop, it.confianza.puntaje) },
    errorRecalculo = errorRecalculo,
)

fun ReporteFiscal.aDto() = ReporteDto(
    anio = anio,
    metodo = metodo.name,
    parametros = ParametrosDto(parametros.uvt, parametros.aniosTenenciaGananciaOcasional, parametros.tarifaGananciaOcasional),
    totalMovidoCop = totalMovidoCop,
    ingresosBrutosCop = ingresosBrutosCop,
    costosCop = costosCop,
    gananciaNetaCop = gananciaNetaCop,
    recompensasCop = recompensasCop,
    categorias = categorias.map { CategoriaDto(it.categoria.name, it.operaciones, it.ingresosCop, it.costosCop, it.gananciaNetaCop) },
    impuestoGananciaOcasionalEstimadoCop = impuestoGananciaOcasionalEstimadoCop,
    umbrales = umbrales.map { UmbralDto(it.nombre, it.descripcion, it.topeUvt, it.topeCop, it.valorCop, it.supera) },
    posicionesAlCierre = posicionesAlCierre.map { PosicionDto(it.activo, it.cantidad.stripTrailingZeros(), it.costoCop) },
    patrimonioCriptoCostoFiscalCop = patrimonioCriptoCostoFiscalCop,
    operaciones = operaciones.map { op ->
        val g = op.ganancia
        OperacionDto(
            g.transaccionId, g.tipo.name, g.fecha, g.activo, g.cantidad.stripTrailingZeros(),
            g.ingresoCop.setScale(2, java.math.RoundingMode.HALF_UP), g.costoCop.setScale(2, java.math.RoundingMode.HALF_UP),
            g.gananciaCop.setScale(2, java.math.RoundingMode.HALF_UP), g.fechaAdquisicion, op.diasTenencia, op.categoria.name, g.costoConocido,
        )
    },
    gananciaMensual = gananciaMensual.sortedBy { it.mes }.map { it.gananciaCop },
    confianza = confianza.puntaje,
    advertencias = confianza.advertencias,
    generadoEn = generadoEn,
)
