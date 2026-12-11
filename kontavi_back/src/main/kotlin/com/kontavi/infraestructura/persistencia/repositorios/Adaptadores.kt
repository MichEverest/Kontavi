package com.kontavi.infraestructura.persistencia.repositorios

import com.kontavi.dominio.modelo.PrecioHistorico
import com.kontavi.dominio.modelo.Transaccion
import com.kontavi.dominio.modelo.Trm
import com.kontavi.dominio.modelo.Wallet
import com.kontavi.dominio.puertos.salida.RepositorioPrecios
import com.kontavi.dominio.puertos.salida.RepositorioTransacciones
import com.kontavi.dominio.puertos.salida.RepositorioTrm
import com.kontavi.dominio.puertos.salida.RepositorioWallets
import com.kontavi.infraestructura.persistencia.entidades.aDominio
import com.kontavi.infraestructura.persistencia.entidades.aEntidad
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Repository
class AdaptadorRepositorioWallets(private val jpa: WalletJpa) : RepositorioWallets {
    @Transactional
    override fun guardar(wallet: Wallet): Wallet = jpa.save(wallet.aEntidad()).aDominio()

    @Transactional(readOnly = true)
    override fun buscar(usuarioId: String, id: UUID) = jpa.findByIdAndUsuarioId(id, usuarioId)?.aDominio()

    @Transactional(readOnly = true)
    override fun buscarPorDireccion(usuarioId: String, direccion: String) =
        jpa.findByUsuarioIdAndDireccion(usuarioId, direccion)?.aDominio()

    @Transactional(readOnly = true)
    override fun listar(usuarioId: String) = jpa.findByUsuarioIdOrderByCreadaEnAsc(usuarioId).map { it.aDominio() }

    @Transactional
    override fun eliminar(id: UUID) = jpa.deleteById(id)
}

@Repository
class AdaptadorRepositorioTransacciones(private val jpa: TransaccionJpa) : RepositorioTransacciones {
    @Transactional
    override fun guardarNuevas(transacciones: List<Transaccion>): Int {
        val unicas = transacciones.distinctBy { Triple(it.usuarioId, it.origen, it.idExterno) }
        val nuevas = unicas
            .groupBy { it.usuarioId to it.origen }
            .flatMap { (clave, grupo) ->
                val existentes = grupo.map { it.idExterno }.chunked(LOTE_CONSULTA)
                    .flatMap { ids -> jpa.idsExistentes(clave.first, clave.second.name, ids) }
                    .toSet()
                grupo.filter { it.idExterno !in existentes }
            }
        jpa.saveAll(nuevas.map { it.aEntidad() })
        return nuevas.size
    }

    @Transactional(readOnly = true)
    override fun listar(usuarioId: String, desde: Instant?, hasta: Instant?) =
        jpa.listar(usuarioId, desde ?: Instant.EPOCH, hasta ?: FUTURO).map { it.aDominio() }

    @Transactional
    override fun eliminarPorWallet(walletId: UUID) = jpa.eliminarPorWallet(walletId)

    private companion object {
        const val LOTE_CONSULTA = 1000
        val FUTURO: Instant = Instant.parse("9999-12-31T00:00:00Z")
    }
}

@Repository
class AdaptadorRepositorioPrecios(private val jpa: PrecioHistoricoJpa) : RepositorioPrecios {
    @Transactional(readOnly = true)
    override fun buscarMasCercano(activo: String, instante: Instant, tolerancia: Duration): PrecioHistorico? {
        val anterior = jpa.findFirstByIdActivoAndIdInstanteBetweenOrderByIdInstanteDesc(activo, instante.minus(tolerancia), instante)
        val posterior = jpa.findFirstByIdActivoAndIdInstanteBetweenOrderByIdInstanteAsc(activo, instante, instante.plus(tolerancia))
        return listOfNotNull(anterior, posterior)
            .minByOrNull { Duration.between(it.id.instante, instante).abs() }
            ?.aDominio()
    }

    @Transactional
    override fun guardarTodos(precios: List<PrecioHistorico>) {
        jpa.saveAll(precios.distinctBy { it.activo to it.instante }.map { it.aEntidad() })
    }
}

@Repository
class AdaptadorRepositorioTrm(private val jpa: TrmJpa) : RepositorioTrm {
    @Transactional(readOnly = true)
    override fun buscar(fecha: LocalDate) = jpa.findById(fecha).orElse(null)?.aDominio()

    @Transactional
    override fun guardarTodas(trms: List<Trm>) {
        jpa.saveAll(trms.distinctBy { it.fecha }.map { it.aEntidad() })
    }
}
