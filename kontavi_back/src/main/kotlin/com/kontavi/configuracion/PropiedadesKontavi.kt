package com.kontavi.configuracion

import org.springframework.boot.context.properties.ConfigurationProperties
import java.math.BigDecimal

@ConfigurationProperties("kontavi")
data class PropiedadesKontavi(
    val cors: Cors = Cors(),
    val helius: Helius = Helius(),
    val coingecko: CoinGecko = CoinGecko(),
    val trm: TrmDatosAbiertos = TrmDatosAbiertos(),
    val precios: Precios = Precios(),
    val solana: Solana = Solana(),
    val fiscal: Fiscal = Fiscal(),
) {
    data class Cors(val origenesPermitidos: List<String> = listOf("http://localhost:4200"))

    data class Helius(
        val urlBase: String = "https://api-mainnet.helius-rpc.com",
        val apiKey: String = "",
        val maxPaginas: Int = 50,
    )

    data class CoinGecko(
        val urlBase: String = "https://api.coingecko.com/api/v3",
        val apiKey: String = "",

        val cabeceraApiKey: String = "x-cg-demo-api-key",
        val ids: Map<String, String> = emptyMap(),
    )

    data class TrmDatosAbiertos(val urlBase: String = "https://www.datos.gov.co")

    data class Precios(val toleranciaHoras: Long = 24)

    data class Solana(val tokens: Map<String, String> = emptyMap())

    data class Fiscal(
        val aniosTenenciaGananciaOcasional: Long = 2,
        val tarifaGananciaOcasional: BigDecimal = BigDecimal("0.15"),
        val topeIngresosBrutosUvt: BigDecimal = BigDecimal(1400),
        val topePatrimonioBrutoUvt: BigDecimal = BigDecimal(4500),
        val topeMovimientosUvt: BigDecimal = BigDecimal(1400),

        val anios: Map<Int, ParametrosAnio> = emptyMap(),
    )

    data class ParametrosAnio(
        val uvt: BigDecimal,
        val tarifaGananciaOcasional: BigDecimal? = null,
        val topeIngresosBrutosUvt: BigDecimal? = null,
        val topePatrimonioBrutoUvt: BigDecimal? = null,
        val topeMovimientosUvt: BigDecimal? = null,
    )
}
