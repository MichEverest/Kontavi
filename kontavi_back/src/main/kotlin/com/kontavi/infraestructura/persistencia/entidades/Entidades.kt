package com.kontavi.infraestructura.persistencia.entidades

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.io.Serializable
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "wallet")
class WalletEntidad(
    @Id var id: UUID,
    @Column(name = "usuario_id") var usuarioId: String,
    var red: String,
    var direccion: String,
    var alias: String?,
    @Column(name = "creada_en") var creadaEn: Instant,
    @Column(name = "ultima_sincronizacion") var ultimaSincronizacion: Instant?,
    @Column(name = "ultima_firma") var ultimaFirma: String?,
)

@Entity
@Table(name = "transaccion")
class TransaccionEntidad(
    @Id var id: UUID,
    @Column(name = "usuario_id") var usuarioId: String,
    var origen: String,
    @Column(name = "id_externo") var idExterno: String,
    var fecha: Instant,
    var tipo: String,
    @Column(name = "activo_entrada") var activoEntrada: String?,
    @Column(name = "cantidad_entrada") var cantidadEntrada: BigDecimal?,
    @Column(name = "activo_salida") var activoSalida: String?,
    @Column(name = "cantidad_salida") var cantidadSalida: BigDecimal?,
    @Column(name = "activo_comision") var activoComision: String?,
    @Column(name = "cantidad_comision") var cantidadComision: BigDecimal?,
    @Column(name = "wallet_id") var walletId: UUID?,
    var descripcion: String?,
)

@Embeddable
data class PrecioHistoricoId(
    var activo: String = "",
    var instante: Instant = Instant.EPOCH,
) : Serializable

@Entity
@Table(name = "precio_historico")
class PrecioHistoricoEntidad(
    @EmbeddedId var id: PrecioHistoricoId,
    @Column(name = "precio_usd") var precioUsd: BigDecimal,
    var fuente: String,
)

@Entity
@Table(name = "trm")
class TrmEntidad(
    @Id var fecha: LocalDate,
    @Column(name = "cop_por_usd") var copPorUsd: BigDecimal,
)
