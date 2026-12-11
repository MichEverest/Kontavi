package com.kontavi.infraestructura.clientesexternos.exchanges

import com.kontavi.dominio.modelo.DatosInvalidos
import com.kontavi.dominio.modelo.Movimiento
import com.kontavi.dominio.modelo.OrigenTransaccion
import com.kontavi.dominio.modelo.TipoTransaccion
import com.kontavi.dominio.puertos.salida.Exchange
import com.kontavi.dominio.servicio.ServicioImportacionExchange
import com.kontavi.dominio.servicio.TransaccionesEnMemoria
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.io.InputStream
import java.math.BigDecimal
import java.time.Instant

class LectoresExchangeTest {
    private fun archivo(nombre: String): InputStream =
        requireNotNull(javaClass.getResourceAsStream("/csv/$nombre")) { "Falta el recurso $nombre" }

    private fun mov(activo: String, cantidad: String) = Movimiento(activo, BigDecimal(cantidad))

    @Nested
    inner class Binance {
        private val lectura = LectorBinance().leer(archivo("binance_historial.csv"))

        @Test
        fun `agrupa las filas de un mismo intercambio en una operacion con comision`() {
            val compraSol = lectura.operaciones.single { it.fecha == Instant.parse("2025-01-15T14:05:10Z") }
            assertThat(compraSol.entrada).isEqualTo(mov("SOL", "3.2"))
            assertThat(compraSol.salida).isEqualTo(mov("USDT", "500"))
            assertThat(compraSol.comision).isEqualTo(mov("SOL", "0.0032"))
        }

        @Test
        fun `entiende el formato antiguo donde ambas patas se llaman Buy`() {
            val compraBtc = lectura.operaciones.single { it.fecha == Instant.parse("2025-02-01T09:00:00Z") }
            assertThat(compraBtc.entrada).isEqualTo(mov("BTC", "0.01"))
            assertThat(compraBtc.salida).isEqualTo(mov("COP", "4000000"))
            assertThat(compraBtc.comision).isEqualTo(mov("BNB", "0.001"))
        }

        @Test
        fun `marca intereses como recompensa, ignora transferencias internas y reporta operaciones desconocidas`() {
            assertThat(lectura.operaciones.single { it.esRecompensa }.entrada).isEqualTo(mov("USDT", "0.12"))
            assertThat(lectura.operaciones).noneMatch { it.descripcion.contains("Transfer Between") }
            assertThat(lectura.filasIgnoradas).singleElement().asString().contains("Operacion Inventada")
            assertThat(lectura.operaciones).hasSize(6)
        }

        @Test
        fun `importa al dominio clasificando y sin duplicar en una segunda carga`() {
            val repositorio = TransaccionesEnMemoria()
            val servicio = ServicioImportacionExchange(listOf(LectorBinance(), LectorBitso()), repositorio)

            val primera = servicio.importar("u1", Exchange.BINANCE, archivo("binance_historial.csv"))
            assertThat(primera.nuevas).isEqualTo(5)
            assertThat(primera.descartadas).isEqualTo(2)
            assertThat(repositorio.guardadas.map { it.tipo }).containsExactlyInAnyOrder(
                TipoTransaccion.PERMUTA, TipoTransaccion.COMPRA, TipoTransaccion.RECOMPENSA, TipoTransaccion.RETIRO, TipoTransaccion.VENTA,
            )
            assertThat(repositorio.guardadas).allMatch { it.origen == OrigenTransaccion.BINANCE }

            val segunda = servicio.importar("u1", Exchange.BINANCE, archivo("binance_historial.csv"))
            assertThat(segunda.nuevas).isZero()
            assertThat(segunda.duplicadas).isEqualTo(5)
        }

        @Test
        fun `rechaza un archivo que no es de Binance`() {
            assertThatThrownBy { LectorBinance().leer(archivo("desconocido.csv")) }.isInstanceOf(DatosInvalidos::class.java)
        }
    }

    @Nested
    inner class Bitso {
        @Test
        fun `lee operaciones de compra y venta segun el lado`() {
            val lectura = LectorBitso().leer(archivo("bitso_operaciones.csv"))

            assertThat(lectura.operaciones).hasSize(3)
            val compra = lectura.operaciones[0]
            assertThat(compra.entrada).isEqualTo(mov("BTC", "0.002"))
            assertThat(compra.salida).isEqualTo(mov("COP", "800000"))
            assertThat(compra.comision).isEqualTo(mov("BTC", "0.000002"))
            assertThat(compra.fecha).isEqualTo(Instant.parse("2025-01-20T15:30:00Z"))

            val venta = lectura.operaciones[1]
            assertThat(venta.entrada).isEqualTo(mov("COP", "450000"))
            assertThat(venta.salida).isEqualTo(mov("BTC", "0.001"))
            assertThat(venta.comision).isEqualTo(mov("COP", "900"))

            assertThat(lectura.operaciones[2].comision).isNull()
            assertThat(lectura.filasIgnoradas).singleElement().asString().contains("par desconocido")
        }

        @Test
        fun `lee fondeos y retiros e ignora otros tipos`() {
            val lectura = LectorBitso().leer(archivo("bitso_fondeos.csv"))

            assertThat(lectura.operaciones).hasSize(3)
            assertThat(lectura.operaciones[1].entrada).isEqualTo(mov("BTC", "0.01"))
            val retiro = lectura.operaciones[2]
            assertThat(retiro.salida).isEqualTo(mov("SOL", "1.5"))
            assertThat(retiro.comision).isEqualTo(mov("SOL", "0.01"))
            assertThat(lectura.filasIgnoradas).hasSize(1)
        }

        @Test
        fun `importa al dominio con los tipos correctos`() {
            val repositorio = TransaccionesEnMemoria()
            val servicio = ServicioImportacionExchange(listOf(LectorBitso()), repositorio)

            servicio.importar("u1", Exchange.BITSO, archivo("bitso_operaciones.csv"))
            servicio.importar("u1", Exchange.BITSO, archivo("bitso_fondeos.csv"))

            assertThat(repositorio.guardadas.map { it.tipo }).containsExactlyInAnyOrder(
                TipoTransaccion.COMPRA, TipoTransaccion.VENTA, TipoTransaccion.PERMUTA, TipoTransaccion.DEPOSITO, TipoTransaccion.RETIRO,
            )
        }

        @Test
        fun `rechaza un formato no reconocido`() {
            assertThatThrownBy { LectorBitso().leer(archivo("desconocido.csv")) }.isInstanceOf(DatosInvalidos::class.java)
        }
    }

    @Test
    fun `el lector CSV respeta comillas, comas internas y BOM`() {
        val csv = LectorCsv.leer("﻿a,\"b c\",d\n1,\"x, \"\"y\"\"\",3\n".byteInputStream())
        val fila = csv.filas.single()
        assertThat(fila.texto("A")).isEqualTo("1")
        assertThat(fila.texto("b_c")).isEqualTo("x, \"y\"")
        assertThat(fila.decimal("d")).isEqualByComparingTo("3")
    }
}
