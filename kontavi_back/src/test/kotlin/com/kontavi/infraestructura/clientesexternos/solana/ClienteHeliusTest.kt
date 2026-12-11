package com.kontavi.infraestructura.clientesexternos.solana

import com.fasterxml.jackson.databind.ObjectMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.web.client.RestClient
import java.time.Instant

class ClienteHeliusTest {
    private val yo = "7xKXtg2CW87d97TXJSDpbD5jBkheTqA83TZRuJosgAsU"
    private val usdc = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v"
    private val cliente = ClienteHelius(RestClient.create(), "clave", mapOf(usdc to "USDC"), 1)

    @Test
    fun `calcula el cambio neto por activo de un swap y la comision pagada`() {
        val json = """
            {
              "signature": "sig1", "timestamp": 1735732800, "fee": 5000, "feePayer": "$yo",
              "type": "SWAP", "description": "swap", "transactionError": null,
              "nativeTransfers": [ { "fromUserAccount": "$yo", "toUserAccount": "pool", "amount": 2000000000 } ],
              "tokenTransfers": [
                { "fromUserAccount": "pool", "toUserAccount": "$yo", "mint": "$usdc", "tokenAmount": 300.5 },
                { "fromUserAccount": "otro", "toUserAccount": "$yo", "mint": "MintRaro111", "tokenAmount": 7 }
              ]
            }
        """.trimIndent()

        val tx = cliente.interpretar(ObjectMapper().readTree(json), yo)!!

        assertThat(tx.firma).isEqualTo("sig1")
        assertThat(tx.fecha).isEqualTo(Instant.parse("2025-01-01T12:00:00Z"))
        assertThat(tx.cambios["SOL"]).isEqualByComparingTo("-2")
        assertThat(tx.cambios["USDC"]).isEqualByComparingTo("300.5")
        assertThat(tx.cambios["SPL:MintRaro111"]).isEqualByComparingTo("7")
        assertThat(tx.comisionSol).isEqualByComparingTo("0.000005")
    }

    @Test
    fun `descarta transacciones fallidas y no asigna comision si pago otro`() {
        val fallida = """{"signature":"s","timestamp":1,"fee":5000,"feePayer":"$yo","transactionError":{"x":1}}"""
        assertThat(cliente.interpretar(ObjectMapper().readTree(fallida), yo)).isNull()

        val recibida = """{"signature":"s2","timestamp":1,"fee":5000,"feePayer":"otro",
            "nativeTransfers":[{"fromUserAccount":"otro","toUserAccount":"$yo","amount":1500000000}]}"""
        val tx = cliente.interpretar(ObjectMapper().readTree(recibida), yo)!!
        assertThat(tx.comisionSol).isNull()
        assertThat(tx.cambios["SOL"]).isEqualByComparingTo("1.5")
    }
}
