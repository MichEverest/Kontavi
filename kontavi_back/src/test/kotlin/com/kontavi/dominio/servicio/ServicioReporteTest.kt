package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.CategoriaFiscal
import com.kontavi.dominio.modelo.DatosInvalidos
import com.kontavi.dominio.modelo.MetodoCosteo
import com.kontavi.dominio.modelo.TipoTransaccion
import com.kontavi.dominio.puertos.salida.ProveedorParametrosFiscales
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.ZoneOffset

class ServicioReporteTest {
    private val transacciones = TransaccionesEnMemoria()
    private val reloj = Clock.fixed(t("2026-02-01T12:00:00Z"), ZoneOffset.UTC)
    private val servicio = ServicioReporte(
        repositorioTransacciones = transacciones,
        valoracion = ServicioValoracion(PreciosEnMemoria(), ProveedorPreciosFijo(mapOf("BTC" to "50000", "SOL" to "100")), TrmEnMemoria(), ClienteTrmFijo("4000")),
        calculadora = CalculadoraGanancias(),
        clasificador = ClasificadorFiscal(),
        parametrosFiscales = ProveedorParametrosFiscales { parametros(it) },
        exportadores = emptyList(),
        reloj = reloj,
    )

    @Test
    fun `usa compras de anos anteriores como costo y solo reporta las ventas del ano pedido`() {
        transacciones.guardarNuevas(
            listOf(
                tx(TipoTransaccion.COMPRA, "2022-06-01T15:00:00Z", entrada = mov("BTC", "1"), salida = mov("COP", "80000000")),
                tx(TipoTransaccion.COMPRA, "2025-01-10T15:00:00Z", entrada = mov("SOL", "10"), salida = mov("COP", "4000000")),
                tx(TipoTransaccion.VENTA, "2024-12-31T15:00:00Z", entrada = mov("COP", "1000"), salida = mov("SOL", "0.000001")),
                tx(TipoTransaccion.VENTA, "2025-07-01T15:00:00Z", entrada = mov("COP", "200000000"), salida = mov("BTC", "1")),
                tx(TipoTransaccion.VENTA, "2025-08-01T15:00:00Z", entrada = mov("COP", "3000000"), salida = mov("SOL", "5")),
                tx(TipoTransaccion.RECOMPENSA, "2025-09-01T15:00:00Z", entrada = mov("SOL", "1")),
                tx(TipoTransaccion.COMPRA, "2026-01-05T15:00:00Z", entrada = mov("SOL", "1"), salida = mov("COP", "1")),
            ),
        )

        val reporte = servicio.generar("u1", 2025, MetodoCosteo.PROMEDIO_PONDERADO)

        val go = reporte.categorias.single { it.categoria == CategoriaFiscal.GANANCIA_OCASIONAL }
        val renta = reporte.categorias.single { it.categoria == CategoriaFiscal.RENTA_LIQUIDA_CEDULA_GENERAL }
        assertThat(go.gananciaNetaCop).isEqualByComparingTo("120000000")
        assertThat(renta.gananciaNetaCop).isEqualByComparingTo("1000000")
        assertThat(reporte.gananciaNetaCop).isEqualByComparingTo("121000000")
        assertThat(reporte.recompensasCop).isEqualByComparingTo("400000")
        assertThat(reporte.impuestoGananciaOcasionalEstimadoCop).isEqualByComparingTo("18000000")
        assertThat(reporte.operaciones).hasSize(2)
        assertThat(reporte.gananciaMensual[6].gananciaCop).isEqualByComparingTo("120000000")

        assertThat(reporte.patrimonioCriptoCostoFiscalCop).isEqualByComparingTo("2400000")
        assertThat(reporte.umbrales.single { it.nombre == "Ingresos brutos" }.supera).isTrue()
        assertThat(reporte.confianza.puntaje).isEqualTo(100)
    }

    @Test
    fun `la confianza baja cuando hay ventas sin costo de adquisicion conocido`() {
        transacciones.guardarNuevas(
            listOf(tx(TipoTransaccion.VENTA, "2025-07-01T15:00:00Z", entrada = mov("COP", "1000000"), salida = mov("BTC", "1"))),
        )
        val reporte = servicio.generar("u1", 2025, MetodoCosteo.PROMEDIO_PONDERADO)

        assertThat(reporte.confianza.puntaje).isEqualTo(50)
        assertThat(reporte.confianza.advertencias).isNotEmpty()
        assertThat(reporte.operaciones.single().ganancia.costoConocido).isFalse()
    }

    @Test
    fun `un usuario sin movimientos obtiene un reporte vacio con confianza completa`() {
        val reporte = servicio.generar("nadie", 2025, MetodoCosteo.FIFO)
        assertThat(reporte.gananciaNetaCop).isEqualByComparingTo("0")
        assertThat(reporte.operaciones).isEmpty()
        assertThat(reporte.confianza.puntaje).isEqualTo(100)
        assertThat(reporte.metodo).isEqualTo(MetodoCosteo.FIFO)
    }

    @Test
    fun `rechaza anos futuros`() {
        assertThatThrownBy { servicio.generar("u1", 2030, MetodoCosteo.FIFO) }.isInstanceOf(DatosInvalidos::class.java)
    }
}
