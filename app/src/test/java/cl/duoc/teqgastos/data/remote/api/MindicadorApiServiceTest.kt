package cl.duoc.teqgastos.data.remote.api

import cl.duoc.teqgastos.data.remote.core.ApiConfig
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.RetrofitClientFactory
import cl.duoc.teqgastos.data.remote.core.UserAgentInterceptor
import cl.duoc.teqgastos.data.remote.datasource.IndicadoresRemoteDataSource
import cl.duoc.teqgastos.domain.validators.GastoValidator
import cl.duoc.teqgastos.utils.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Pruebas unitarias de integración HTTP con `MockWebServer` para la API pública chilena `mindicador.cl`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MindicadorApiServiceTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var server: MockWebServer
    private lateinit var dataSource: IndicadoresRemoteDataSource

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()

        val client = RetrofitClientFactory.createOkHttpClient(
            interceptors = listOf(UserAgentInterceptor()),
            enableLogging = false
        )
        val service = RetrofitClientFactory.createRetrofit(
            baseUrl = server.url("/").toString(),
            okHttpClient = client
        ).create(MindicadorApiService::class.java)

        dataSource = IndicadoresRemoteDataSource(service)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun obtenerTasasCambioEnVivo_parseaUfYDolarDeMindicadorYEnviaHeaders() = runTest {
        val jsonPayload = """
            {
              "version": "1.7.0",
              "autor": "mindicador.cl",
              "fecha": "2026-11-23T12:00:00.000Z",
              "uf": {
                "codigo": "uf",
                "nombre": "Unidad de fomento (UF)",
                "unidad_medida": "Pesos",
                "fecha": "2026-11-23T03:00:00.000Z",
                "valor": 38450.75
              },
              "dolar": {
                "codigo": "dolar",
                "nombre": "Dólar observado",
                "unidad_medida": "Pesos",
                "fecha": "2026-11-23T03:00:00.000Z",
                "valor": 962.40
              }
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(jsonPayload))

        val resultado = dataSource.obtenerTasasCambioEnVivo()
        val request = server.takeRequest()

        assertEquals("/api", request.path)
        assertEquals(ApiConfig.USER_AGENT, request.getHeader("User-Agent"))
        assertEquals(ApiConfig.ACCEPT_LANGUAGE, request.getHeader("Accept-Language"))

        assertTrue(resultado is ApiResult.Success)
        val tasas = (resultado as ApiResult.Success).data
        assertEquals(38450.75, tasas.valorUfClp, 0.001)
        assertEquals(962.40, tasas.valorUsdClp, 0.001)
        assertEquals("2026-11-23", tasas.fechaIndicadores)
        assertTrue(tasas.esEnVivo)
        assertEquals("API mindicador.cl", tasas.fuente)
    }

    @Test
    fun obtenerTasasCambioEnVivo_usaRespaldoSeguroSiIndicadoresVienenNulos() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"version":"1.7.0"}"""))

        val resultado = dataSource.obtenerTasasCambioEnVivo()
        assertTrue(resultado is ApiResult.Success)
        val tasas = (resultado as ApiResult.Success).data
        assertEquals(GastoValidator.TASA_UF_CLP_DEFAULT, tasas.valorUfClp, 0.001)
        assertEquals(GastoValidator.TASA_USD_CLP_DEFAULT, tasas.valorUsdClp, 0.001)
        assertFalse(tasas.esEnVivo)
    }

    @Test
    fun obtenerTasasCambioEnVivo_retornaHttpErrorAnteFalla500() = runTest {
        server.enqueue(MockResponse().setResponseCode(500).setBody("Internal Server Error"))
        server.enqueue(MockResponse().setResponseCode(500).setBody("Internal Server Error"))

        val resultado = dataSource.obtenerTasasCambioEnVivo()
        assertTrue(resultado is ApiResult.Error.HttpError)
        assertEquals(500, (resultado as ApiResult.Error.HttpError).code)
    }

    @Test
    fun obtenerTasasCambioEnVivo_retornaSerializationErrorAnteJsonCorrupto() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("<html>No es JSON</html>"))

        val resultado = dataSource.obtenerTasasCambioEnVivo()
        assertTrue(resultado is ApiResult.Error.SerializationError)
    }
}
