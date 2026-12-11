package com.kontavi.infraestructura.persistencia.repositorios

import com.kontavi.infraestructura.persistencia.entidades.PrecioHistoricoEntidad
import com.kontavi.infraestructura.persistencia.entidades.PrecioHistoricoId
import com.kontavi.infraestructura.persistencia.entidades.TransaccionEntidad
import com.kontavi.infraestructura.persistencia.entidades.TrmEntidad
import com.kontavi.infraestructura.persistencia.entidades.WalletEntidad
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

interface WalletJpa : JpaRepository<WalletEntidad, UUID> {
    fun findByIdAndUsuarioId(id: UUID, usuarioId: String): WalletEntidad?

    fun findByUsuarioIdAndDireccion(usuarioId: String, direccion: String): WalletEntidad?

    fun findByUsuarioIdOrderByCreadaEnAsc(usuarioId: String): List<WalletEntidad>
}

interface TransaccionJpa : JpaRepository<TransaccionEntidad, UUID> {
    @Query(
        """select t from TransaccionEntidad t
           where t.usuarioId = :usuarioId and t.fecha >= :desde and t.fecha < :hasta
           order by t.fecha asc""",
    )
    fun listar(@Param("usuarioId") usuarioId: String, @Param("desde") desde: Instant, @Param("hasta") hasta: Instant): List<TransaccionEntidad>

    @Query("select t.idExterno from TransaccionEntidad t where t.usuarioId = :usuarioId and t.origen = :origen and t.idExterno in :ids")
    fun idsExistentes(
        @Param("usuarioId") usuarioId: String,
        @Param("origen") origen: String,
        @Param("ids") ids: Collection<String>,
    ): List<String>

    @Modifying
    @Query("delete from TransaccionEntidad t where t.walletId = :walletId")
    fun eliminarPorWallet(@Param("walletId") walletId: UUID)
}

interface PrecioHistoricoJpa : JpaRepository<PrecioHistoricoEntidad, PrecioHistoricoId> {
    fun findFirstByIdActivoAndIdInstanteBetweenOrderByIdInstanteDesc(activo: String, desde: Instant, hasta: Instant): PrecioHistoricoEntidad?

    fun findFirstByIdActivoAndIdInstanteBetweenOrderByIdInstanteAsc(activo: String, desde: Instant, hasta: Instant): PrecioHistoricoEntidad?
}

interface TrmJpa : JpaRepository<TrmEntidad, LocalDate>
