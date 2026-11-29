package cl.duoc.teqgastos.data.remote.core

import cl.duoc.teqgastos.utils.MainDispatcherRule
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

/**
 * Pruebas unitarias de Módulo 1: `safeApiCall`, `ApiResult`, reintentos con backoff y configuración ngrok.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SafeApiCallTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Before
    fun setUp() {
        ApiRuntimeConfig.resetDefaults()
    }

    @After
    fun tearDown() {
        ApiRuntimeConfig.resetDefaults()
    }

    @Test
    fun safeApiCall_retornaSuccess_cuandoBloqueEjecutaCorrectamente() = runTest {
        val result = safeApiCall(source = "TestAPI") { "OK" }
        assertTrue(result is ApiResult.Success)
        assertEquals("OK", result.getOrNull())
        assertEquals("TestAPI", (result as ApiResult.Success).source)
    }

    @Test
    fun safeApiCall_noReintentaHttp401_yRetornaHttpError() = runTest {
        var intentos = 0
        val result = safeApiCall(source = "AuthAPI", maxRetries = 2, initialDelayMillis = 1L) {
            intentos++
            throw httpException(401, """{"error":"UNAUTHORIZED"}""")
        }

        assertEquals("HTTP 401 no debe reintentarse", 1, intentos)
        assertTrue(result is ApiResult.Error.HttpError)
        assertEquals(401, (result as ApiResult.Error.HttpError).code)
    }

    @Test
    fun safeApiCall_reintentaHttp503_yRecuperaEnSegundoIntento() = runTest {
        var intentos = 0
        val result = safeApiCall(source = "NgrokAPI", maxRetries = 2, initialDelayMillis = 1L) {
            intentos++
            if (intentos == 1) {
                throw httpException(503, "Service Unavailable")
            }
            "RECUPERADO"
        }

        assertEquals("Debe haber realizado 2 intentos", 2, intentos)
        assertTrue(result is ApiResult.Success)
        assertEquals("RECUPERADO", result.getOrNull())
    }

    @Test
    fun safeApiCall_mapeaTimeoutYUnknownHostANetworkError() = runTest {
        val resTimeout = safeApiCall(maxRetries = 0, initialDelayMillis = 1L) {
            throw SocketTimeoutException("timeout")
        }
        assertTrue(resTimeout is ApiResult.Error.NetworkError)

        val resHost = safeApiCall(maxRetries = 1, initialDelayMillis = 1L) {
            throw UnknownHostException("api.teqmed.cl")
        }
        assertTrue(resHost is ApiResult.Error.NetworkError)

        var intentosIo = 0
        val resIo = safeApiCall(maxRetries = 1, initialDelayMillis = 1L) {
            intentosIo++
            throw IOException("connection reset")
        }
        assertEquals(2, intentosIo)
        assertTrue(resIo is ApiResult.Error.NetworkError)
    }

    @Test
    fun safeApiCall_mapeaSerializationExceptionASerializationError() = runTest {
        val result = safeApiCall(source = "Mindicador") {
            throw SerializationException("Unexpected JSON token")
        }
        assertTrue(result is ApiResult.Error.SerializationError)
        assertTrue((result as ApiResult.Error.SerializationError).message.contains("JSON"))
    }

    @Test
    fun apiConfig_detectaYNormalizaUrlsNgrokCorrectamente() {
        assertTrue(ApiConfig.isNgrokUrl("https://abc123.ngrok-free.app/api/v1/"))
        assertTrue(ApiConfig.isNgrokUrl("https://demo.ngrok-free.dev"))
        assertFalse(ApiConfig.isNgrokUrl("https://api.teqmed.cl/v1/"))

        assertEquals(
            "https://abc123.ngrok-free.app/api/v1/",
            ApiRuntimeConfig.normalizarUrlBase("abc123.ngrok-free.app/api/v1")
        )
        assertEquals(
            "http://10.0.2.2:8080/api/v1/",
            ApiRuntimeConfig.normalizarUrlBase("http://10.0.2.2:8080/api/v1")
        )
        assertEquals(
            "http://10.0.2.2:8080/api/v1/",
            ApiRuntimeConfig.normalizarUrlBase("10.0.2.2:8080/api/v1")
        )
        assertEquals(
            "http://localhost:8080/api/v1/",
            ApiRuntimeConfig.normalizarUrlBase("localhost:8080/api/v1")
        )
        assertNull(ApiRuntimeConfig.normalizarUrlBase("url-sin-esquema"))

        val configurado = ApiRuntimeConfig.configureBackendEndpoint(
            url = "https://teqmed-demo.ngrok-free.app/api/v1",
            disableMockOnSuccess = true
        )
        assertTrue(configurado)
        assertFalse(ApiRuntimeConfig.useMockBackend)
        assertEquals("https://teqmed-demo.ngrok-free.app/api/v1/", ApiRuntimeConfig.backendBaseUrl)
        assertTrue(ApiRuntimeConfig.settings.value.isNgrokUrl)
    }

    @Test
    fun sessionTokenProvider_guardaYLimpiaTokenCorrectamente() {
        val provider = InMemorySessionTokenProvider()
        assertFalse(provider.hasActiveToken.value)
        assertNull(provider.getAccessToken())

        provider.saveAccessToken("  jwt_demo_token_123  ")
        assertTrue(provider.hasActiveToken.value)
        assertEquals("jwt_demo_token_123", provider.getAccessToken())

        provider.clearToken()
        assertFalse(provider.hasActiveToken.value)
        assertNull(provider.getAccessToken())
    }

    private fun httpException(code: Int, body: String): HttpException {
        val responseBody = body.toResponseBody("application/json".toMediaType())
        val response = Response.error<String>(code, responseBody)
        assertNotNull(response)
        return HttpException(response)
    }
}
