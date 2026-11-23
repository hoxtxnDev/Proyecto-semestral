package cl.duoc.teqgastos.data.remote.api

import cl.duoc.teqgastos.data.remote.core.ApiConfig
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.RetrofitClientFactory
import cl.duoc.teqgastos.data.remote.core.UserAgentInterceptor
import cl.duoc.teqgastos.data.remote.datasource.GeocodingRemoteDataSource
import cl.duoc.teqgastos.utils.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Pruebas unitarias de integración HTTP con `MockWebServer` para geocodificación inversa (Nominatim).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NominatimApiServiceTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var server: MockWebServer
    private lateinit var dataSource: GeocodingRemoteDataSource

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
        ).create(NominatimApiService::class.java)

        dataSource = GeocodingRemoteDataSource(service)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun resolverDireccion_parseaCalleYCiudadDeConcepcionYEnviaUserAgent() = runTest {
        val payload = """
            {
              "place_id": 123456,
              "lat": "-36.8270",
              "lon": "-73.0503",
              "display_name": "Av. Bernardo O'Higgins 450, Concepción, Región del Biobío, Chile",
              "address": {
                "road": "Av. Bernardo O'Higgins",
                "house_number": "450",
                "city": "Concepción",
                "state": "Región del Biobío",
                "country": "Chile"
              }
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(payload))

        val res = dataSource.resolverDireccion(-36.8270, -73.0503)
        val req = server.takeRequest()

        assertTrue(req.path!!.startsWith("/reverse"))
        assertTrue(req.path!!.contains("lat=-36.827"))
        assertTrue(req.path!!.contains("lon=-73.0503"))
        assertTrue(req.path!!.contains("format=jsonv2"))
        assertEquals(ApiConfig.USER_AGENT, req.getHeader("User-Agent"))

        assertTrue(res is ApiResult.Success)
        val ubicacion = (res as ApiResult.Success).data
        assertEquals("Av. Bernardo O'Higgins 450, Concepción", ubicacion.direccionCorta)
        assertTrue(ubicacion.esDesdeApi)
    }

    @Test
    fun resolverDireccion_usaDisplayNameCuandoAddressNoVienePresente() = runTest {
        val payload = """
            {
              "display_name": "Hospital Regional Guillermo Grant Benavente, Concepción, Biobío, Chile"
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(payload))

        val res = dataSource.resolverDireccion(-36.8290, -73.0401)
        assertTrue(res is ApiResult.Success)
        val ubicacion = (res as ApiResult.Success).data
        assertEquals("Hospital Regional Guillermo Grant Benavente, Concepción", ubicacion.direccionCorta)
    }
}
