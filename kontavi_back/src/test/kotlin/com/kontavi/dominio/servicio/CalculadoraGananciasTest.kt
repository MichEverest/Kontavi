package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.MetodoCosteo.FIFO
import com.kontavi.dominio.modelo.MetodoCosteo.PROMEDIO_PONDERADO
import com.kontavi.dominio.modelo.TipoTransaccion
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class CalculadoraGananciasTest {
    private val calculadora = CalculadoraGanancias()

    private fun BigDecimal.redondeado() = setScale(2, java.math.RoundingMode.HALF_UP)

    @Test
    fun `compra y venta total realiza la diferencia entre ingreso y costo`() {
        val resultado = calculadora.calcular(
            listOf(
                compra("2025-01-10T15:00:00Z", "BTC", "1", "100000000"),
                venta("2025-06-10T15:00:00Z", "BTC", "1", "130000000"),
            ),
            PROMEDIO_PONDERADO,
        )

        val ganancia = resultado.ganancias.single()
        assertThat(ganancia.costoCop.redondeado()).isEqualByComparingTo("100000000")
        assertThat(ganancia.gananciaCop.redondeado()).isEqualByComparingTo("30000000")
        assertThat(ganancia.costoConocido).isTrue()
        assertThat(resultado.posicionesFinales).isEmpty()
    }

    @Nested
    inner class MultiplesComprasYVentaParcial {
        private val historial = listOf(
            compra("2025-01-01T12:00:00Z", "ETH", "1", "100"),
            compra("2025-02-01T12:00:00Z", "ETH", "1", "200"),
            venta("2025-03-01T12:00:00Z", "ETH", "1", "300"),
        )

        @Test
        fun `con promedio ponderado el costo es el promedio de todas las unidades`() {
            val resultado = calculadora.calcular(historial, PROMEDIO_PONDERADO)

            assertThat(resultado.ganancias.sumOf { it.costoCop }.redondeado()).isEqualByComparingTo("150")
            assertThat(resultado.ganancias.sumOf { it.gananciaCop }.redondeado()).isEqualByComparingTo("150")
            val restante = resultado.posicionesFinales.single()
            assertThat(restante.cantidad).isEqualByComparingTo("1")
            assertThat(restante.costoCop.redondeado()).isEqualByComparingTo("150")
        }

        @Test
        fun `con FIFO el costo es el del lote mas antiguo`() {
            val resultado = calculadora.calcular(historial, FIFO)

            assertThat(resultado.ganancias.single().costoCop.redondeado()).isEqualByComparingTo("100")
            assertThat(resultado.ganancias.single().gananciaCop.redondeado()).isEqualByComparingTo("200")
            assertThat(resultado.posicionesFinales.single().costoCop.redondeado()).isEqualByComparingTo("200")
        }
    }

    @Test
    fun `ventas parciales sucesivas mantienen el costo promedio y agotan el inventario sin residuos`() {
        val resultado = calculadora.calcular(
            listOf(
                compra("2025-01-01T12:00:00Z", "SOL", "3", "1000"),
                venta("2025-02-01T12:00:00Z", "SOL", "1", "500"),
                venta("2025-03-01T12:00:00Z", "SOL", "1", "500"),
                venta("2025-04-01T12:00:00Z", "SOL", "1", "500"),
            ),
            PROMEDIO_PONDERADO,
        )

        assertThat(resultado.ganancias).hasSize(3)
        assertThat(resultado.ganancias.sumOf { it.costoCop }.redondeado()).isEqualByComparingTo("1000")
        assertThat(resultado.ganancias.sumOf { it.gananciaCop }.redondeado()).isEqualByComparingTo("500")
        assertThat(resultado.posicionesFinales).isEmpty()
    }

    @Test
    fun `una compra posterior a una venta parcial recalcula el promedio`() {
        val resultado = calculadora.calcular(
            listOf(
                compra("2025-01-01T12:00:00Z", "SOL", "2", "200"),
                venta("2025-02-01T12:00:00Z", "SOL", "1", "150"),
                compra("2025-03-01T12:00:00Z", "SOL", "1", "400"),
                venta("2025-04-01T12:00:00Z", "SOL", "1", "300"),
            ),
            PROMEDIO_PONDERADO,
        )

        assertThat(resultado.ganancias.map { it.costoCop.redondeado() }).containsExactly(d("100.00"), d("250.00"))
        assertThat(resultado.posicionesFinales.single().costoCop.redondeado()).isEqualByComparingTo("250")
    }

    @Test
    fun `una venta que consume lotes de distinta antiguedad se parte en porciones con su fecha de adquisicion`() {
        val resultado = calculadora.calcular(
            listOf(
                compra("2022-01-01T12:00:00Z", "BTC", "1", "100"),
                compra("2024-06-01T12:00:00Z", "BTC", "1", "300"),
                venta("2025-01-01T12:00:00Z", "BTC", "1.5", "900"),
            ),
            PROMEDIO_PONDERADO,
        )

        assertThat(resultado.ganancias).hasSize(2)
        val (antigua, reciente) = resultado.ganancias
        assertThat(antigua.fechaAdquisicion).isEqualTo(t("2022-01-01T12:00:00Z"))
        assertThat(antigua.cantidad).isEqualByComparingTo("1")
        assertThat(reciente.fechaAdquisicion).isEqualTo(t("2024-06-01T12:00:00Z"))
        assertThat(reciente.cantidad).isEqualByComparingTo("0.5")

        assertThat(antigua.costoCop.redondeado()).isEqualByComparingTo("200")
        assertThat(reciente.costoCop.redondeado()).isEqualByComparingTo("100")
        assertThat(antigua.ingresoCop.redondeado()).isEqualByComparingTo("600")
        assertThat(reciente.ingresoCop.redondeado()).isEqualByComparingTo("300")
        assertThat(resultado.ganancias.sumOf { it.ingresoCop }.redondeado()).isEqualByComparingTo("900")
    }

    @Test
    fun `vender mas de lo registrado toma el faltante con costo cero y lo marca como desconocido`() {
        val resultado = calculadora.calcular(
            listOf(
                compra("2025-01-01T12:00:00Z", "SOL", "1", "100"),
                venta("2025-02-01T12:00:00Z", "SOL", "3", "600"),
            ),
            PROMEDIO_PONDERADO,
        )

        assertThat(resultado.ganancias).hasSize(2)
        val faltante = resultado.ganancias.single { !it.costoConocido }
        assertThat(faltante.cantidad).isEqualByComparingTo("2")
        assertThat(faltante.costoCop).isEqualByComparingTo("0")
        assertThat(faltante.fechaAdquisicion).isEqualTo(t("2025-02-01T12:00:00Z"))
        assertThat(resultado.ganancias.sumOf { it.gananciaCop }.redondeado()).isEqualByComparingTo("500")
        assertThat(resultado.advertencias).anyMatch { it.contains("más SOL de los registrados") }
    }

    @Test
    fun `la comision suma al costo en compras y resta del ingreso en ventas`() {
        val resultado = calculadora.calcular(
            listOf(
                compra("2025-01-01T12:00:00Z", "BTC", "1", "1000", comisionCop = "10"),
                venta("2025-02-01T12:00:00Z", "BTC", "1", "1500", comisionCop = "15"),
            ),
            PROMEDIO_PONDERADO,
        )

        val g = resultado.ganancias.single()
        assertThat(g.costoCop.redondeado()).isEqualByComparingTo("1010")
        assertThat(g.ingresoCop.redondeado()).isEqualByComparingTo("1485")
        assertThat(g.gananciaCop.redondeado()).isEqualByComparingTo("475")
    }

    @Test
    fun `una comision pagada en cripto retira esas unidades del inventario`() {
        val resultado = calculadora.calcular(
            listOf(
                compra("2025-01-01T12:00:00Z", "BNB", "10", "1000"),
                valorada(
                    tx(TipoTransaccion.COMPRA, "2025-01-02T12:00:00Z", entrada = mov("BTC", "1"), salida = mov("COP", "5000"), comision = mov("BNB", "1")),
                    "5000", comisionCop = "100",
                ),
            ),
            PROMEDIO_PONDERADO,
        )

        val bnb = resultado.posicionesFinales.single { it.activo == "BNB" }
        assertThat(bnb.cantidad).isEqualByComparingTo("9")
        assertThat(bnb.costoCop.redondeado()).isEqualByComparingTo("900")
        assertThat(resultado.posicionesFinales.single { it.activo == "BTC" }.costoCop.redondeado()).isEqualByComparingTo("5100")
        assertThat(resultado.ganancias).isEmpty()
    }

    @Test
    fun `la permuta realiza ganancia del activo entregado y crea un lote del recibido a valor de mercado`() {
        val resultado = calculadora.calcular(
            listOf(
                compra("2025-01-01T12:00:00Z", "SOL", "10", "4000000"),
                valorada(tx(TipoTransaccion.PERMUTA, "2025-03-01T12:00:00Z", entrada = mov("USDC", "1500"), salida = mov("SOL", "10")), "6000000"),
            ),
            PROMEDIO_PONDERADO,
        )

        assertThat(resultado.ganancias.single().gananciaCop.redondeado()).isEqualByComparingTo("2000000")
        assertThat(resultado.ganancias.single().tipo).isEqualTo(TipoTransaccion.PERMUTA)
        val usdc = resultado.posicionesFinales.single()
        assertThat(usdc.activo).isEqualTo("USDC")
        assertThat(usdc.costoCop.redondeado()).isEqualByComparingTo("6000000")
    }

    @Test
    fun `la recompensa es ingreso y crea un lote con ese valor como costo`() {
        val resultado = calculadora.calcular(
            listOf(
                valorada(tx(TipoTransaccion.RECOMPENSA, "2025-01-01T12:00:00Z", entrada = mov("SOL", "1")), "500"),
                venta("2025-02-01T12:00:00Z", "SOL", "1", "800"),
            ),
            PROMEDIO_PONDERADO,
        )

        assertThat(resultado.recompensas.single().valorCop).isEqualByComparingTo("500")
        assertThat(resultado.ganancias.single().gananciaCop.redondeado()).isEqualByComparingTo("300")
    }

    @Test
    fun `depositos y retiros no alteran el inventario ni realizan ganancia`() {
        val resultado = calculadora.calcular(
            listOf(
                compra("2025-01-01T12:00:00Z", "SOL", "2", "200"),
                valorada(tx(TipoTransaccion.RETIRO, "2025-01-02T12:00:00Z", salida = mov("SOL", "2")), "300"),
                valorada(tx(TipoTransaccion.DEPOSITO, "2025-01-02T12:05:00Z", entrada = mov("SOL", "2")), "300"),
            ),
            PROMEDIO_PONDERADO,
        )

        assertThat(resultado.ganancias).isEmpty()
        assertThat(resultado.posicionesFinales.single().cantidad).isEqualByComparingTo("2")
        assertThat(resultado.posicionesFinales.single().costoCop.redondeado()).isEqualByComparingTo("200")
    }

    @Test
    fun `con la misma fecha la compra se procesa antes que la venta aunque llegue despues`() {
        val resultado = calculadora.calcular(
            listOf(
                venta("2025-01-01T12:00:00Z", "BTC", "1", "150"),
                compra("2025-01-01T12:00:00Z", "BTC", "1", "100"),
            ),
            FIFO,
        )

        assertThat(resultado.ganancias.single().costoConocido).isTrue()
        assertThat(resultado.ganancias.single().gananciaCop.redondeado()).isEqualByComparingTo("50")
    }

    @Test
    fun `una venta sin valor en COP descuenta inventario pero no inventa ganancia`() {
        val resultado = calculadora.calcular(
            listOf(
                compra("2025-01-01T12:00:00Z", "BTC", "2", "200"),
                valorada(tx(TipoTransaccion.VENTA, "2025-02-01T12:00:00Z", entrada = mov("MXN", "10"), salida = mov("BTC", "1")), null),
            ),
            PROMEDIO_PONDERADO,
        )

        assertThat(resultado.ganancias).isEmpty()
        assertThat(resultado.posicionesFinales.single().cantidad).isEqualByComparingTo("1")
        assertThat(resultado.advertencias).anyMatch { it.contains("no se calcula su ganancia") }
    }

    @Test
    fun `la venta con perdida produce ganancia negativa`() {
        val resultado = calculadora.calcular(
            listOf(compra("2025-01-01T12:00:00Z", "ETH", "1", "1000"), venta("2025-02-01T12:00:00Z", "ETH", "1", "700")),
            PROMEDIO_PONDERADO,
        )
        assertThat(resultado.ganancias.single().gananciaCop.redondeado()).isEqualByComparingTo("-300")
    }

    @Test
    fun `los inventarios de activos distintos son independientes`() {
        val resultado = calculadora.calcular(
            listOf(
                compra("2025-01-01T12:00:00Z", "BTC", "1", "1000"),
                compra("2025-01-01T12:00:00Z", "ETH", "1", "10"),
                venta("2025-02-01T12:00:00Z", "ETH", "1", "20"),
            ),
            PROMEDIO_PONDERADO,
        )
        assertThat(resultado.ganancias.single().costoCop.redondeado()).isEqualByComparingTo("10")
        assertThat(resultado.posicionesFinales.single().activo).isEqualTo("BTC")
    }
}
