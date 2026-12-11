package com.kontavi.infraestructura.clientesexternos.precios

import com.fasterxml.jackson.databind.JsonNode
import com.kontavi.dominio.modelo.PrecioHistorico
import com.kontavi.dominio.modelo.ServicioExternoNoDisponible
import com.kontavi.dominio.puertos.salida.ClienteProveedorPrecios
import org.springframework.http.HttpStatus
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import java.math.BigDecimal
import java.time.Instant

class ClienteCoinGecko(
    private val restClient: RestClient,
    private val idsPorSimbolo: Map<String, String>,
    private val esperaTrasLimite: Long = 60_000,
) : ClienteProveedorPrecios {
    override fun soporta(activo: String) = activo in idsPorSimbolo || activo.startsWith(PREFIJO_SPL)

    override fun obtenerPrecios(activo: String, desde: Instant, hasta: Instant): List<PrecioHistorico> {
        val ruta = idsPorSimbolo[activo]?.let { "/coins/$it/market_chart/range" }
            ?: "/coins/solana/contract/${activo.removePrefix(PREFIJO_SPL)}/market_chart/range"
        val respuesta = conReintento {
            restClient.get()
                .uri { b ->
                    b.path(ruta)
                        .queryParam("vs_currency", "usd")
                        .queryParam("from", desde.epochSecond)
                        .queryParam("to", hasta.epochSecond)
                        .build()
                }
                .retrieve()
                .body(JsonNode::class.java)
        } ?: return emptyList()

        return respuesta.path("prices").map { punto ->
            PrecioHistorico(
                activo = activo,
                instante = Instant.ofEpochMilli(punto[0].asLong()),
                precioUsd = BigDecimal(punto[1].asText()),
                fuente = "coingecko",
            )
        }
    }

    private fun <T> conReintento(llamada: () -> T): T = try {
        try {
            llamada()
        } catch (e: HttpClientErrorException) {
            if (e.statusCode != HttpStatus.TOO_MANY_REQUESTS) throw e
            Thread.sleep(esperaTrasLimite)
            llamada()
        }
    } catch (e: RestClientException) {
        throw ServicioExternoNoDisponible("CoinGecko", e)
    }

    private companion object {
        const val PREFIJO_SPL = "SPL:"
    }
}
