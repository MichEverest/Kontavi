package com.kontavi.infraestructura.clientesexternos.solana

import com.fasterxml.jackson.databind.JsonNode
import com.kontavi.dominio.modelo.Activos
import com.kontavi.dominio.modelo.ServicioExternoNoDisponible
import com.kontavi.dominio.modelo.TransaccionCadena
import com.kontavi.dominio.puertos.salida.ClienteBlockchainSolana
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import java.math.BigDecimal
import java.time.Instant

class ClienteHelius(
    private val restClient: RestClient,
    private val apiKey: String,
    private val tokensConocidos: Map<String, String>,
    private val maxPaginas: Int,
) : ClienteBlockchainSolana {
    override fun obtenerTransacciones(direccion: String, hastaFirma: String?): List<TransaccionCadena> {
        if (apiKey.isBlank()) throw ServicioExternoNoDisponible("Helius (falta KONTAVI_HELIUS_API_KEY)")
        val resultado = mutableListOf<TransaccionCadena>()
        var antesDe: String? = null
        repeat(maxPaginas) {
            val pagina = pedirPagina(direccion, antesDe, hastaFirma)
            if (pagina.isEmpty) return resultado
            pagina.forEach { nodo -> interpretar(nodo, direccion)?.let(resultado::add) }
            antesDe = pagina.last().path("signature").asText()
            if (pagina.size() < TAMANO_PAGINA) return resultado
        }
        return resultado
    }

    private fun pedirPagina(direccion: String, antesDe: String?, hastaFirma: String?): JsonNode = try {
        restClient.get()
            .uri { b ->
                b.path("/v0/addresses/{direccion}/transactions")
                    .queryParam("api-key", apiKey)
                    .queryParam("limit", TAMANO_PAGINA)
                    .apply { if (antesDe != null) queryParam("before", antesDe) }
                    .apply { if (hastaFirma != null) queryParam("until", hastaFirma) }
                    .build(direccion)
            }
            .retrieve()
            .body(JsonNode::class.java) ?: throw ServicioExternoNoDisponible("Helius")
    } catch (e: RestClientException) {
        throw ServicioExternoNoDisponible("Helius", e)
    }

    internal fun interpretar(nodo: JsonNode, direccion: String): TransaccionCadena? {
        if (!nodo.path("transactionError").isMissingOrNullNode()) return null
        val cambios = mutableMapOf<String, BigDecimal>()

        nodo.path("nativeTransfers").forEach { t ->
            val sol = BigDecimal(t.path("amount").asText("0")).movePointLeft(9)
            if (t.path("toUserAccount").asText() == direccion) cambios.merge("SOL", sol, BigDecimal::add)
            if (t.path("fromUserAccount").asText() == direccion) cambios.merge("SOL", sol.negate(), BigDecimal::add)
        }
        nodo.path("tokenTransfers").forEach { t ->
            val mint = t.path("mint").asText()
            val activo = tokensConocidos[mint]?.let(Activos::normalizar) ?: "SPL:$mint"
            val cantidad = BigDecimal(t.path("tokenAmount").asText("0"))
            if (t.path("toUserAccount").asText() == direccion) cambios.merge(activo, cantidad, BigDecimal::add)
            if (t.path("fromUserAccount").asText() == direccion) cambios.merge(activo, cantidad.negate(), BigDecimal::add)
        }

        val comision = if (nodo.path("feePayer").asText() == direccion) {
            BigDecimal(nodo.path("fee").asText("0")).movePointLeft(9)
        } else {
            null
        }
        return TransaccionCadena(
            firma = nodo.path("signature").asText(),
            fecha = Instant.ofEpochSecond(nodo.path("timestamp").asLong()),
            cambios = cambios.mapValues { it.value.stripTrailingZeros() }.filterValues { it.signum() != 0 },
            comisionSol = comision,
            descripcion = nodo.path("description").asText("").ifBlank { nodo.path("type").asText(null) },
        )
    }

    private fun JsonNode.isMissingOrNullNode() = isMissingNode || isNull

    private companion object {
        const val TAMANO_PAGINA = 100
    }
}
