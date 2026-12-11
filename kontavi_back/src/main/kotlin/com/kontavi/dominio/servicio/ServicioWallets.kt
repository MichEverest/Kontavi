package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.Conflicto
import com.kontavi.dominio.modelo.DatosInvalidos
import com.kontavi.dominio.modelo.Movimiento
import com.kontavi.dominio.modelo.OrigenTransaccion
import com.kontavi.dominio.modelo.RecursoNoEncontrado
import com.kontavi.dominio.modelo.Red
import com.kontavi.dominio.modelo.ResultadoImportacion
import com.kontavi.dominio.modelo.Transaccion
import com.kontavi.dominio.modelo.TransaccionCadena
import com.kontavi.dominio.modelo.Wallet
import com.kontavi.dominio.puertos.entrada.GestionarWalletsUseCase
import com.kontavi.dominio.puertos.entrada.ImportarWalletUseCase
import com.kontavi.dominio.puertos.salida.ClienteBlockchainSolana
import com.kontavi.dominio.puertos.salida.RepositorioTransacciones
import com.kontavi.dominio.puertos.salida.RepositorioWallets
import java.math.BigDecimal
import java.time.Clock
import java.util.UUID

class ServicioWallets(
    private val repositorioWallets: RepositorioWallets,
    private val repositorioTransacciones: RepositorioTransacciones,
    private val clienteSolana: ClienteBlockchainSolana,
    private val reloj: Clock,
) : GestionarWalletsUseCase, ImportarWalletUseCase {
    override fun registrar(usuarioId: String, direccion: String, alias: String?): Wallet {
        val limpia = direccion.trim()
        if (!Wallet.direccionSolanaValida(limpia)) throw DatosInvalidos("La dirección no es una dirección pública de Solana válida")
        if (repositorioWallets.buscarPorDireccion(usuarioId, limpia) != null) throw Conflicto("Esa wallet ya está registrada")
        return repositorioWallets.guardar(
            Wallet(usuarioId = usuarioId, red = Red.SOLANA, direccion = limpia, alias = alias?.trim()?.ifBlank { null }, creadaEn = reloj.instant()),
        )
    }

    override fun listar(usuarioId: String): List<Wallet> = repositorioWallets.listar(usuarioId)

    override fun eliminar(usuarioId: String, walletId: UUID) {
        val wallet = buscar(usuarioId, walletId)
        repositorioTransacciones.eliminarPorWallet(wallet.id)
        repositorioWallets.eliminar(wallet.id)
    }

    override fun sincronizar(usuarioId: String, walletId: UUID): ResultadoImportacion {
        val wallet = buscar(usuarioId, walletId)
        val historial = clienteSolana.obtenerTransacciones(wallet.direccion, wallet.ultimaFirma)
        val convertidas = historial.flatMap { convertir(it, wallet) }
        val nuevas = repositorioTransacciones.guardarNuevas(convertidas)
        repositorioWallets.guardar(
            wallet.copy(ultimaSincronizacion = reloj.instant(), ultimaFirma = historial.firstOrNull()?.firma ?: wallet.ultimaFirma),
        )
        val descartadas = historial.count { tx -> convertidas.none { it.idExterno.substringBefore('#') == tx.firma } }
        return ResultadoImportacion(
            leidas = historial.size,
            nuevas = nuevas,
            duplicadas = convertidas.size - nuevas,
            descartadas = descartadas,
            advertencias = emptyList(),
        )
    }

    private fun buscar(usuarioId: String, walletId: UUID) =
        repositorioWallets.buscar(usuarioId, walletId) ?: throw RecursoNoEncontrado("Wallet no encontrada")

    internal fun convertir(cadena: TransaccionCadena, wallet: Wallet): List<Transaccion> {
        val cambios = cadena.cambios.filterValues { it.signum() != 0 }
        val salidas = cambios.filterValues { it.signum() < 0 }.toMutableMap()
        val entradas = cambios.filterValues { it.signum() > 0 }

        var comisionSol = cadena.comisionSol ?: BigDecimal.ZERO
        val solMenor = salidas["SOL"]
        if (solMenor != null && salidas.size > 1 && solMenor.abs() < POLVO_SOL) {
            comisionSol += solMenor.abs()
            salidas.remove("SOL")
        }

        val principalSalida = salidas.entries.firstOrNull()
        val principalEntrada = entradas.entries.firstOrNull()
        val movimientos = buildList<Pair<Movimiento?, Movimiento?>> {
            add(principalEntrada?.let { Movimiento(it.key, it.value) } to principalSalida?.let { Movimiento(it.key, it.value.abs()) })
            entradas.entries.drop(1).forEach { add(Movimiento(it.key, it.value) to null) }
            salidas.entries.drop(1).forEach { add(null to Movimiento(it.key, it.value.abs())) }
        }.filter { (e, s) -> e != null || s != null }

        val comision = comisionSol.takeIf { it.signum() > 0 }?.let { Movimiento("SOL", it) }
        return movimientos.mapIndexedNotNull { i, (entrada, salida) ->
            val tipo = Transaccion.clasificar(entrada, salida) ?: return@mapIndexedNotNull null
            Transaccion(
                usuarioId = wallet.usuarioId,
                origen = OrigenTransaccion.WALLET_SOLANA,
                idExterno = if (i == 0) cadena.firma else "${cadena.firma}#$i",
                fecha = cadena.fecha,
                tipo = tipo,
                entrada = entrada,
                salida = salida,
                comision = if (i == 0) comision else null,
                walletId = wallet.id,
                descripcion = cadena.descripcion,
            )
        }
    }

    private companion object {
        val POLVO_SOL = BigDecimal("0.01")
    }
}
