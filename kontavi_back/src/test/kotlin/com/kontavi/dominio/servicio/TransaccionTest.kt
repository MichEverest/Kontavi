package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.Activos
import com.kontavi.dominio.modelo.Movimiento
import com.kontavi.dominio.modelo.TipoTransaccion
import com.kontavi.dominio.modelo.Transaccion
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class TransaccionTest {
    @Test
    fun `clasifica segun los movimientos`() {
        assertThat(Transaccion.clasificar(mov("BTC", "1"), mov("COP", "1"))).isEqualTo(TipoTransaccion.COMPRA)
        assertThat(Transaccion.clasificar(mov("COP", "1"), mov("BTC", "1"))).isEqualTo(TipoTransaccion.VENTA)
        assertThat(Transaccion.clasificar(mov("USDT", "1"), mov("BTC", "1"))).isEqualTo(TipoTransaccion.PERMUTA)
        assertThat(Transaccion.clasificar(mov("BTC", "1"), null)).isEqualTo(TipoTransaccion.DEPOSITO)
        assertThat(Transaccion.clasificar(mov("BTC", "1"), null, esRecompensa = true)).isEqualTo(TipoTransaccion.RECOMPENSA)
        assertThat(Transaccion.clasificar(null, mov("BTC", "1"))).isEqualTo(TipoTransaccion.RETIRO)
    }

    @Test
    fun `los movimientos solo de fiat quedan fuera del calculo`() {
        assertThat(Transaccion.clasificar(mov("COP", "1"), null)).isNull()
        assertThat(Transaccion.clasificar(null, mov("USD", "1"))).isNull()
        assertThat(Transaccion.clasificar(mov("USD", "1"), mov("COP", "1"))).isNull()
    }

    @Test
    fun `una venta mal formada se rechaza al construirla`() {
        assertThatThrownBy { tx(TipoTransaccion.VENTA, "2025-01-01T00:00:00Z", entrada = mov("BTC", "1"), salida = mov("COP", "1")) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `un movimiento no admite cantidades cero o negativas`() {
        assertThatThrownBy { Movimiento("BTC", d("0")) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { Movimiento("BTC", d("-1")) }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `normaliza alias de simbolos entre fuentes`() {
        assertThat(Activos.normalizar(" wsol ")).isEqualTo("SOL")
        assertThat(Activos.normalizar("xbt")).isEqualTo("BTC")
        assertThat(Activos.normalizar("usdc")).isEqualTo("USDC")
    }
}
