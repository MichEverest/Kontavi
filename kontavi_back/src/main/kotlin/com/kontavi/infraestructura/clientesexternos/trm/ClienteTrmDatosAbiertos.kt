package com.kontavi.infraestructura.clientesexternos.trm

import com.fasterxml.jackson.databind.JsonNode
import com.kontavi.dominio.modelo.ServicioExternoNoDisponible
import com.kontavi.dominio.modelo.Trm
import com.kontavi.dominio.puertos.salida.ClienteTRM
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

class ClienteTrmDatosAbiertos(private val restClient: RestClient) : ClienteTRM {
    override fun obtenerTrm(desde: LocalDate, hasta: LocalDate): List<Trm> {
        val filtro = "vigenciahasta >= '${desde}T00:00:00' AND vigenciadesde <= '${hasta}T00:00:00'"
        val registros = try {
            restClient.get()
                .uri { b ->
                    b.path("/resource/32sa-8pi3.json")
                        .queryParam("\$where", "{filtro}")
                        .queryParam("\$order", "vigenciadesde")
                        .queryParam("\$limit", 50_000)
                        .build(mapOf("filtro" to filtro))
                }
                .retrieve()
                .body(JsonNode::class.java)
        } catch (e: RestClientException) {
            throw ServicioExternoNoDisponible("TRM datos.gov.co", e)
        } ?: return emptyList()

        return registros.flatMap { r ->
            val valor = BigDecimal(r.path("valor").asText().replace(",", ""))
            val inicio = maxOf(LocalDateTime.parse(r.path("vigenciadesde").asText().take(19)).toLocalDate(), desde)
            val fin = minOf(LocalDateTime.parse(r.path("vigenciahasta").asText().take(19)).toLocalDate(), hasta)
            generateSequence(inicio) { it.plusDays(1) }.takeWhile { !it.isAfter(fin) }.map { Trm(it, valor) }.toList()
        }
    }
}
