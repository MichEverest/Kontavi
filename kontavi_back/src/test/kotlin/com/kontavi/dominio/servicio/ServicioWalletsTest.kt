package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.Conflicto
import com.kontavi.dominio.modelo.DatosInvalidos
import com.kontavi.dominio.modelo.RecursoNoEncontrado
import com.kontavi.dominio.modelo.TipoTransaccion
import com.kontavi.dominio.modelo.TransaccionCadena
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID

class ServicioWalletsTest {
    private val direccion = "7xKXtg2CW87d97TXJSDpbD5jBkheTqA83TZRuJosgAsU"
    private val transacciones = TransaccionesEnMemoria()
    private val solana = SolanaFijo()
    private val servicio = ServicioWallets(WalletsEnMemoria(), transacciones, solana, Clock.fixed(t("2025-06-01T00:00:00Z"), ZoneOffset.UTC))

    private fun cadena(firma: String, vararg cambios: Pair<String, String>, comision: String? = "0.000005") =
        TransaccionCadena(firma, t("2025-05-01T12:00:00Z"), cambios.associate { it.first to d(it.second) }, comision?.let(::d), null)

    @Test
    fun `rechaza direcciones que no son base58 de Solana`() {
        assertThatThrownBy { servicio.registrar("u1", "0xABCDEF", null) }.isInstanceOf(DatosInvalidos::class.java)
    }

    @Test
    fun `no permite registrar dos veces la misma wallet`() {
        servicio.registrar("u1", direccion, "Principal")
        assertThatThrownBy { servicio.registrar("u1", direccion, null) }.isInstanceOf(Conflicto::class.java)
    }

    @Test
    fun `un usuario no puede sincronizar la wallet de otro`() {
        val wallet = servicio.registrar("u1", direccion, null)
        assertThatThrownBy { servicio.sincronizar("u2", wallet.id) }.isInstanceOf(RecursoNoEncontrado::class.java)
        assertThatThrownBy { servicio.sincronizar("u1", UUID.randomUUID()) }.isInstanceOf(RecursoNoEncontrado::class.java)
    }

    @Test
    fun `un swap se convierte en permuta con la comision de red`() {
        val wallet = servicio.registrar("u1", direccion, null)
        val convertidas = servicio.convertir(cadena("firma1", "SOL" to "-2", "USDC" to "300"), wallet)

        val permuta = convertidas.single()
        assertThat(permuta.tipo).isEqualTo(TipoTransaccion.PERMUTA)
        assertThat(permuta.salida).isEqualTo(mov("SOL", "2"))
        assertThat(permuta.entrada).isEqualTo(mov("USDC", "300"))
        assertThat(permuta.comision).isEqualTo(mov("SOL", "0.000005"))
        assertThat(permuta.idExterno).isEqualTo("firma1")
    }

    @Test
    fun `el SOL menor que acompana un swap de tokens se trata como comision`() {
        val wallet = servicio.registrar("u1", direccion, null)
        val convertidas = servicio.convertir(cadena("f", "USDC" to "-100", "BONK" to "5000000", "SOL" to "-0.00203928"), wallet)

        val permuta = convertidas.single()
        assertThat(permuta.salida!!.activo).isEqualTo("USDC")
        assertThat(permuta.comision!!.cantidad).isEqualByComparingTo("0.00204428")
    }

    @Test
    fun `una recepcion simple es un deposito y un envio es un retiro`() {
        val wallet = servicio.registrar("u1", direccion, null)
        assertThat(servicio.convertir(cadena("a", "SOL" to "5", comision = null), wallet).single().tipo).isEqualTo(TipoTransaccion.DEPOSITO)
        assertThat(servicio.convertir(cadena("b", "SOL" to "-5"), wallet).single().tipo).isEqualTo(TipoTransaccion.RETIRO)
    }

    @Test
    fun `sincronizar guarda lo nuevo, ignora duplicados y continua desde la ultima firma`() {
        val wallet = servicio.registrar("u1", direccion, null)
        solana.historial = listOf(cadena("f2", "SOL" to "1"), cadena("f1", "SOL" to "2"))

        val primera = servicio.sincronizar("u1", wallet.id)
        assertThat(primera.nuevas).isEqualTo(2)
        assertThat(transacciones.guardadas).allMatch { it.walletId == wallet.id }

        val segunda = servicio.sincronizar("u1", wallet.id)
        assertThat(solana.ultimaHastaFirma).isEqualTo("f2")
        assertThat(segunda.nuevas).isZero()
        assertThat(segunda.duplicadas).isEqualTo(2)
    }

    @Test
    fun `eliminar una wallet borra sus transacciones`() {
        val wallet = servicio.registrar("u1", direccion, null)
        solana.historial = listOf(cadena("f1", "SOL" to "2"))
        servicio.sincronizar("u1", wallet.id)

        servicio.eliminar("u1", wallet.id)

        assertThat(transacciones.guardadas).isEmpty()
        assertThat(servicio.listar("u1")).isEmpty()
    }
}
