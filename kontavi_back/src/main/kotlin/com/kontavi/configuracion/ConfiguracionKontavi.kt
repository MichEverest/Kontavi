package com.kontavi.configuracion

import com.kontavi.aplicacion.casosdeuso.ImportarExchangeYRecalcularReporte
import com.kontavi.aplicacion.casosdeuso.ImportarWalletYRecalcularReporte
import com.kontavi.dominio.modelo.DatosInvalidos
import com.kontavi.dominio.modelo.ParametrosFiscales
import com.kontavi.dominio.puertos.salida.ClienteBlockchainSolana
import com.kontavi.dominio.puertos.salida.ClienteProveedorPrecios
import com.kontavi.dominio.puertos.salida.ClienteTRM
import com.kontavi.dominio.puertos.salida.ExportadorReporte
import com.kontavi.dominio.puertos.salida.LectorExportacionExchange
import com.kontavi.dominio.puertos.salida.ProveedorParametrosFiscales
import com.kontavi.dominio.puertos.salida.RepositorioPrecios
import com.kontavi.dominio.puertos.salida.RepositorioTransacciones
import com.kontavi.dominio.puertos.salida.RepositorioTrm
import com.kontavi.dominio.puertos.salida.RepositorioWallets
import com.kontavi.dominio.servicio.CalculadoraGanancias
import com.kontavi.dominio.servicio.ClasificadorFiscal
import com.kontavi.dominio.servicio.ServicioImportacionExchange
import com.kontavi.dominio.servicio.ServicioReporte
import com.kontavi.dominio.servicio.ServicioTransacciones
import com.kontavi.dominio.servicio.ServicioValoracion
import com.kontavi.dominio.servicio.ServicioWallets
import com.kontavi.infraestructura.clientesexternos.exchanges.LectorBinance
import com.kontavi.infraestructura.clientesexternos.exchanges.LectorBitso
import com.kontavi.infraestructura.clientesexternos.precios.ClienteCoinGecko
import com.kontavi.infraestructura.clientesexternos.solana.ClienteHelius
import com.kontavi.infraestructura.clientesexternos.trm.ClienteTrmDatosAbiertos
import com.kontavi.infraestructura.exportacion.ExportadorExcel
import com.kontavi.infraestructura.exportacion.ExportadorPdf
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import java.time.Clock
import java.time.Duration

@Configuration
@EnableConfigurationProperties(PropiedadesKontavi::class)
class ConfiguracionKontavi(private val propiedades: PropiedadesKontavi) {
    @Bean
    fun reloj(): Clock = Clock.systemUTC()

    private fun restClient(urlBase: String, configurar: RestClient.Builder.() -> Unit = {}): RestClient {
        val fabrica = SimpleClientHttpRequestFactory().apply {
            setConnectTimeout(Duration.ofSeconds(10))
            setReadTimeout(Duration.ofSeconds(60))
        }
        return RestClient.builder().baseUrl(urlBase).requestFactory(fabrica).apply(configurar).build()
    }

    @Bean
    fun clienteSolana(): ClienteBlockchainSolana = with(propiedades.helius) {
        ClienteHelius(restClient(urlBase), apiKey, propiedades.solana.tokens, maxPaginas)
    }

    @Bean
    fun clientePrecios(): ClienteProveedorPrecios = with(propiedades.coingecko) {
        ClienteCoinGecko(
            restClient(urlBase) { if (apiKey.isNotBlank()) defaultHeader(cabeceraApiKey, apiKey) },
            ids.mapKeys { it.key.uppercase() },
        )
    }

    @Bean
    fun clienteTrm(): ClienteTRM = ClienteTrmDatosAbiertos(restClient(propiedades.trm.urlBase))

    @Bean
    fun lectorBinance(): LectorExportacionExchange = LectorBinance()

    @Bean
    fun lectorBitso(): LectorExportacionExchange = LectorBitso()

    @Bean
    fun exportadorPdf(): ExportadorReporte = ExportadorPdf()

    @Bean
    fun exportadorExcel(): ExportadorReporte = ExportadorExcel()

    @Bean
    fun parametrosFiscales(): ProveedorParametrosFiscales = ProveedorParametrosFiscales { anio ->
        val general = propiedades.fiscal
        val delAnio = general.anios[anio]
            ?: throw DatosInvalidos("No hay parámetros fiscales (UVT) configurados para $anio: agréguelos en kontavi.fiscal.anios")
        ParametrosFiscales(
            anio = anio,
            uvt = delAnio.uvt,
            aniosTenenciaGananciaOcasional = general.aniosTenenciaGananciaOcasional,
            tarifaGananciaOcasional = delAnio.tarifaGananciaOcasional ?: general.tarifaGananciaOcasional,
            topeIngresosBrutosUvt = delAnio.topeIngresosBrutosUvt ?: general.topeIngresosBrutosUvt,
            topePatrimonioBrutoUvt = delAnio.topePatrimonioBrutoUvt ?: general.topePatrimonioBrutoUvt,
            topeMovimientosUvt = delAnio.topeMovimientosUvt ?: general.topeMovimientosUvt,
        )
    }

    @Bean
    fun calculadoraGanancias() = CalculadoraGanancias()

    @Bean
    fun clasificadorFiscal() = ClasificadorFiscal()

    @Bean
    fun servicioValoracion(
        precios: RepositorioPrecios,
        proveedor: ClienteProveedorPrecios,
        trm: RepositorioTrm,
        clienteTrm: ClienteTRM,
    ) = ServicioValoracion(precios, proveedor, trm, clienteTrm, Duration.ofHours(propiedades.precios.toleranciaHoras))

    @Bean
    fun servicioWallets(wallets: RepositorioWallets, transacciones: RepositorioTransacciones, solana: ClienteBlockchainSolana, reloj: Clock) =
        ServicioWallets(wallets, transacciones, solana, reloj)

    @Bean
    fun servicioImportacionExchange(lectores: List<LectorExportacionExchange>, transacciones: RepositorioTransacciones) =
        ServicioImportacionExchange(lectores, transacciones)

    @Bean
    fun servicioTransacciones(transacciones: RepositorioTransacciones) = ServicioTransacciones(transacciones)

    @Bean
    fun servicioReporte(
        transacciones: RepositorioTransacciones,
        valoracion: ServicioValoracion,
        calculadora: CalculadoraGanancias,
        clasificador: ClasificadorFiscal,
        parametros: ProveedorParametrosFiscales,
        exportadores: List<ExportadorReporte>,
        reloj: Clock,
    ) = ServicioReporte(transacciones, valoracion, calculadora, clasificador, parametros, exportadores, reloj)

    @Bean
    fun importarWalletYRecalcular(wallets: ServicioWallets, reporte: ServicioReporte, reloj: Clock) =
        ImportarWalletYRecalcularReporte(wallets, reporte, reloj, ClasificadorFiscal.ZONA_COLOMBIA)

    @Bean
    fun importarExchangeYRecalcular(importacion: ServicioImportacionExchange, reporte: ServicioReporte, reloj: Clock) =
        ImportarExchangeYRecalcularReporte(importacion, reporte, reloj, ClasificadorFiscal.ZONA_COLOMBIA)

    @Bean
    fun cors(): WebMvcConfigurer = object : WebMvcConfigurer {
        override fun addCorsMappings(registry: CorsRegistry) {
            registry.addMapping("/api/**")
                .allowedOrigins(*propiedades.cors.origenesPermitidos.toTypedArray())
                .allowedMethods("GET", "POST", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Content-Disposition")
        }
    }
}
