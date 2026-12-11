package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.CategoriaFiscal
import com.kontavi.dominio.modelo.GananciaRealizada
import com.kontavi.dominio.modelo.TipoTransaccion
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.util.UUID

class ClasificadorFiscalTest {
    private val clasificador = ClasificadorFiscal()

    private fun ganancia(adquisicion: String, venta: String, ingreso: String = "100", costo: String = "50") = GananciaRealizada(
        transaccionId = UUID.randomUUID(), tipo = TipoTransaccion.VENTA, fecha = t(venta), activo = "BTC", cantidad = d("1"),
        ingresoCop = d(ingreso), costoCop = d(costo), fechaAdquisicion = t(adquisicion), costoConocido = true,
    )

    @Test
    fun `dos anos exactos de tenencia es ganancia ocasional`() {
        val op = clasificador.categorizar(ganancia("2023-03-15T15:00:00Z", "2025-03-15T15:00:00Z"), parametros())
        assertThat(op.categoria).isEqualTo(CategoriaFiscal.GANANCIA_OCASIONAL)
        assertThat(op.diasTenencia).isEqualTo(731)
    }

    @Test
    fun `un dia menos de dos anos es renta liquida de la cedula general`() {
        val op = clasificador.categorizar(ganancia("2023-03-15T15:00:00Z", "2025-03-14T15:00:00Z"), parametros())
        assertThat(op.categoria).isEqualTo(CategoriaFiscal.RENTA_LIQUIDA_CEDULA_GENERAL)
    }

    @Test
    fun `las fechas se evaluan en hora de Colombia`() {
        val op = clasificador.categorizar(ganancia("2023-03-15T01:00:00Z", "2025-03-14T15:00:00Z"), parametros())
        assertThat(op.categoria).isEqualTo(CategoriaFiscal.GANANCIA_OCASIONAL)
    }

    @Test
    fun `el plazo de tenencia es configurable`() {
        val op = clasificador.categorizar(
            ganancia("2024-03-15T15:00:00Z", "2025-03-15T15:00:00Z"),
            parametros().copy(aniosTenenciaGananciaOcasional = 1),
        )
        assertThat(op.categoria).isEqualTo(CategoriaFiscal.GANANCIA_OCASIONAL)
    }

    @Test
    fun `resume por categoria y estima el impuesto de ganancia ocasional`() {
        val p = parametros()
        val ops = listOf(
            ganancia("2020-01-01T15:00:00Z", "2025-01-01T15:00:00Z", ingreso = "1000", costo = "400"),
            ganancia("2020-01-01T15:00:00Z", "2025-02-01T15:00:00Z", ingreso = "500", costo = "600"),
            ganancia("2025-01-01T15:00:00Z", "2025-03-01T15:00:00Z", ingreso = "300", costo = "100"),
        ).map { clasificador.categorizar(it, p) }

        val resumen = clasificador.resumir(ops)
        val go = resumen.single { it.categoria == CategoriaFiscal.GANANCIA_OCASIONAL }
        val renta = resumen.single { it.categoria == CategoriaFiscal.RENTA_LIQUIDA_CEDULA_GENERAL }

        assertThat(go.operaciones).isEqualTo(2)
        assertThat(go.gananciaNetaCop).isEqualByComparingTo("500")
        assertThat(renta.gananciaNetaCop).isEqualByComparingTo("200")
        assertThat(clasificador.impuestoGananciaOcasional(resumen, p)).isEqualByComparingTo("75")
    }

    @Test
    fun `una perdida neta en ganancia ocasional no genera impuesto negativo`() {
        val p = parametros()
        val ops = listOf(ganancia("2020-01-01T15:00:00Z", "2025-01-01T15:00:00Z", ingreso = "100", costo = "900"))
            .map { clasificador.categorizar(it, p) }
        assertThat(clasificador.impuestoGananciaOcasional(clasificador.resumir(ops), p)).isEqualByComparingTo("0")
    }

    @Test
    fun `evalua los topes de declaracion en UVT del ano`() {
        val p = parametros()
        val umbrales = clasificador.evaluarUmbrales(p, ingresosBrutosCop = d("70000000"), patrimonioCop = d("1000000"), totalMovidoCop = d("0"))

        val ingresos = umbrales.single { it.nombre == "Ingresos brutos" }
        assertThat(ingresos.topeCop).isEqualByComparingTo("69718600")
        assertThat(ingresos.supera).isTrue()
        assertThat(umbrales.single { it.nombre == "Patrimonio bruto" }.supera).isFalse()
        assertThat(umbrales.single { it.nombre == "Patrimonio bruto" }.topeCop).isEqualByComparingTo("224095500")
    }
}
