package com.kontavi.dominio.servicio

import com.kontavi.dominio.modelo.TipoTransaccion
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ServicioValoracionTest {
    private val precios = PreciosEnMemoria()
    private val trm = TrmEnMemoria()

    private fun servicio(proveedor: ProveedorPreciosFijo = ProveedorPreciosFijo(mapOf("SOL" to "150", "USDC" to "1")), clienteTrm: ClienteTrmFijo = ClienteTrmFijo("4000")) =
        ServicioValoracion(precios, proveedor, trm, clienteTrm)

    @Test
    fun `una compra en COP vale exactamente lo pagado sin consultar precios`() {
        val proveedor = ProveedorPreciosFijo(mapOf("SOL" to "150"))
        val v = servicio(proveedor).valorar(listOf(tx(TipoTransaccion.COMPRA, "2025-05-01T15:00:00Z", entrada = mov("SOL", "2"), salida = mov("COP", "1234567"))))

        assertThat(v.single().valorCop).isEqualByComparingTo("1234567")
        assertThat(proveedor.llamadas).isZero()
    }

    @Test
    fun `una operacion en USD se convierte con la TRM del dia`() {
        val v = servicio().valorar(listOf(tx(TipoTransaccion.VENTA, "2025-05-01T15:00:00Z", entrada = mov("USD", "100"), salida = mov("SOL", "1"))))
        assertThat(v.single().valorCop).isEqualByComparingTo("400000")
        assertThat(v.single().trm).isEqualByComparingTo("4000")
    }

    @Test
    fun `una permuta se valora con el precio en USD del activo recibido por la TRM`() {
        val v = servicio().valorar(listOf(tx(TipoTransaccion.PERMUTA, "2025-05-01T15:00:00Z", entrada = mov("SOL", "2"), salida = mov("USDC", "300"))))
        assertThat(v.single().valorCop).isEqualByComparingTo("1200000")
    }

    @Test
    fun `la segunda valoracion usa la cache y no vuelve a llamar a los proveedores`() {
        val proveedor = ProveedorPreciosFijo(mapOf("SOL" to "150"))
        val clienteTrm = ClienteTrmFijo("4000")
        val transacciones = listOf(tx(TipoTransaccion.RECOMPENSA, "2025-05-01T15:00:00Z", entrada = mov("SOL", "1")))

        servicio(proveedor, clienteTrm).valorar(transacciones)
        servicio(proveedor, clienteTrm).valorar(transacciones)

        assertThat(proveedor.llamadas).isEqualTo(1)
        assertThat(clienteTrm.llamadas).isEqualTo(1)
    }

    @Test
    fun `agrupa operaciones cercanas del mismo activo en una sola llamada al proveedor`() {
        val proveedor = ProveedorPreciosFijo(mapOf("SOL" to "150"))
        servicio(proveedor).valorar(
            (1..20).map { dia -> tx(TipoTransaccion.RECOMPENSA, "2025-05-%02dT15:00:00Z".format(dia), entrada = mov("SOL", "1")) },
        )
        assertThat(proveedor.llamadas).isEqualTo(1)
    }

    @Test
    fun `la fecha de la TRM es la de Colombia, no la UTC`() {
        trm.trms[java.time.LocalDate.parse("2025-04-30")] = com.kontavi.dominio.modelo.Trm(java.time.LocalDate.parse("2025-04-30"), d("4100"))
        trm.trms[java.time.LocalDate.parse("2025-05-01")] = com.kontavi.dominio.modelo.Trm(java.time.LocalDate.parse("2025-05-01"), d("4200"))

        val v = servicio().valorar(listOf(tx(TipoTransaccion.VENTA, "2025-05-01T02:00:00Z", entrada = mov("USD", "1"), salida = mov("SOL", "1"))))
        assertThat(v.single().valorCop).isEqualByComparingTo("4100")
    }

    @Test
    fun `si la TRM no esta disponible la transaccion queda sin valor y con advertencia`() {
        val v = servicio(clienteTrm = ClienteTrmFijo(null))
            .valorar(listOf(tx(TipoTransaccion.VENTA, "2025-05-01T15:00:00Z", entrada = mov("USD", "100"), salida = mov("SOL", "1"))))

        assertThat(v.single().valorCop).isNull()
        assertThat(v.single().advertencias).anyMatch { it.contains("TRM") }
    }

    @Test
    fun `un activo que el proveedor no conoce queda sin valor`() {
        val v = servicio().valorar(listOf(tx(TipoTransaccion.DEPOSITO, "2025-05-01T15:00:00Z", entrada = mov("SPL:desconocido", "5"))))
        assertThat(v.single().valorCop).isNull()
        assertThat(v.single().advertencias).anyMatch { it.contains("SPL:desconocido") }
    }

    @Test
    fun `la comision en cripto se valora a precio de mercado`() {
        val v = servicio().valorar(
            listOf(tx(TipoTransaccion.COMPRA, "2025-05-01T15:00:00Z", entrada = mov("USDC", "100"), salida = mov("COP", "400000"), comision = mov("SOL", "0.01"))),
        )
        assertThat(v.single().comisionCop).isEqualByComparingTo("6000")
    }
}
