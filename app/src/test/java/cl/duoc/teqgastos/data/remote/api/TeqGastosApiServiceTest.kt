package cl.duoc.teqgastos.data.remote.api

import cl.duoc.teqgastos.data.local.entities.GastoEntity
import cl.duoc.teqgastos.data.local.entities.RendicionEntity
import cl.duoc.teqgastos.data.remote.core.ApiConfig
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeConfig
import cl.duoc.teqgastos.data.remote.core.AuthInterceptor
import cl.duoc.teqgastos.data.remote.core.InMemorySessionTokenProvider
import cl.duoc.teqgastos.data.remote.core.RetrofitClientFactory
import cl.duoc.teqgastos.data.remote.datasource.TeqGastosRemoteDataSource
import cl.duoc.teqgastos.data.remote.dto.CrearRendicionRequestDto
import cl.duoc.teqgastos.data.remote.dto.ErpExportRequestDto
import cl.duoc.teqgastos.data.remote.dto.GastoDto
import cl.duoc.teqgastos.data.remote.mock.TeqGastosMockInterceptor
import cl.duoc.teqgastos.utils.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Pruebas unitarias de integración HTTP con `MockWebServer` para `TeqGastosApiService`:
 * - Verifica cabecera `ngrok-skip-browser-warning: true` y `Authorization: Bearer <JWT>`.
 * - Verifica enrutamiento dinámico vía `createDynamicBaseUrlInterceptor` (simulando túnel ngrok).
 * - Verifica `TeqGastosMockInterceptor` de extremo a extremo.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TeqGastosApiServiceTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var server: MockWebServer
    private lateinit var tokenProvider: InMemorySessionTokenProvider

    @Before
    fun setUp() {
        ApiRuntimeConfig.resetDefaults()
        server = MockWebServer()
        server.start()
        tokenProvider = InMemorySessionTokenProvider()
    }

    @After
    fun tearDown() {
        ApiRuntimeConfig.resetDefaults()
        server.shutdown()
    }

    @Test
    fun dynamicBaseUrlYAuthInterceptor_enrutanANgrokConHeaderSkipWarningYBearerJwt() = runTest {
        tokenProvider.saveAccessToken("jwt_ngrok_prod_999")
        val simulatedNgrokBaseUrl = server.url("/api/v1/").toString()
        ApiRuntimeConfig.configureBackendEndpoint(simulatedNgrokBaseUrl, disableMockOnSuccess = true)

        val client = RetrofitClientFactory.createOkHttpClient(
            interceptors = listOf(
                RetrofitClientFactory.createDynamicBaseUrlInterceptor(),
                AuthInterceptor(tokenProvider),
                TeqGastosMockInterceptor()
            ),
            enableLogging = false
        )
        val service = RetrofitClientFactory.createRetrofit(
            baseUrl = ApiConfig.TEQGASTOS_API_BASE_URL,
            okHttpClient = client
        ).create(TeqGastosApiService::class.java)
        val remote = TeqGastosRemoteDataSource(service)

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"status":"UP","service":"Backend ngrok","version":"1.0.0","mode":"NGROK","timestamp":1700000000000}""")
        )

        val healthRes = remote.checkHealth()
        val reqHealth = server.takeRequest()

        assertTrue(healthRes is ApiResult.Success)
        assertEquals("UP", (healthRes as ApiResult.Success).data.status)
        assertEquals("/api/v1/health", reqHealth.path)
        assertEquals("true", reqHealth.getHeader("ngrok-skip-browser-warning"))
        assertEquals("Bearer jwt_ngrok_prod_999", reqHealth.getHeader("Authorization"))
        assertEquals(ApiConfig.CLIENT_APP_HEADER, reqHealth.getHeader("X-Client-App"))
        assertNotNull(reqHealth.getHeader("X-Request-Id"))

        // Verifica también preservación de query params en GET /rendiciones
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))
        val listRes = remote.obtenerRendiciones(rol = "JEFATURA", estado = RendicionEntity.ESTADO_PENDIENTE_JEFATURA)
        val reqList = server.takeRequest()
        assertTrue(listRes is ApiResult.Success)
        assertEquals("/api/v1/rendiciones?rol=JEFATURA&estado=PENDIENTE_JEFATURA", reqList.path)
    }

    @Test
    fun mockInterceptor_procesaFlujoCompletoLoginRendicionTeqRutaYErp() = runTest {
        ApiRuntimeConfig.setUseMockBackend(true)

        val client = RetrofitClientFactory.createOkHttpClient(
            interceptors = listOf(
                AuthInterceptor(tokenProvider),
                TeqGastosMockInterceptor()
            ),
            enableLogging = false
        )
        val service = RetrofitClientFactory.createRetrofit(
            baseUrl = ApiConfig.TEQGASTOS_API_BASE_URL,
            okHttpClient = client
        ).create(TeqGastosApiService::class.java)
        val remote = TeqGastosRemoteDataSource(service)

        // 1. Health check
        val health = remote.checkHealth()
        assertTrue(health is ApiResult.Success)
        assertEquals("MOCK_LOCAL", (health as ApiResult.Success).data.mode)

        // 2. Login exitoso y fallido
        val loginOk = remote.login("tecnico@teqmed.cl", "123456")
        assertTrue(loginOk is ApiResult.Success)
        val jwt = (loginOk as ApiResult.Success).data.accessToken
        assertTrue(jwt.startsWith("eyJ"))

        val loginFail = remote.login("tecnico@teqmed.cl", "wrong")
        assertTrue(loginFail is ApiResult.Error.HttpError)
        assertEquals(401, (loginFail as ApiResult.Error.HttpError).code)

        // 3. Crear rendición
        val created = remote.crearRendicion(
            CrearRendicionRequestDto(
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                fechaCreacion = 1_700_000_000_000L,
                montoTotalClp = 15000.0,
                estado = RendicionEntity.ESTADO_BORRADOR
            )
        )
        assertTrue(created is ApiResult.Success)
        val rendicionDto = (created as ApiResult.Success).data
        assertTrue(rendicionDto.remoteId!!.startsWith("SRV-REND-"))

        // 4. Actualizar estado vía PATCH
        val updated = remote.actualizarEstadoRendicion(
            rendicionId = rendicionDto.id,
            nuevoEstado = RendicionEntity.ESTADO_APROBADA,
            comentarioRevision = "Aprobado por Jefatura"
        )
        assertTrue(updated is ApiResult.Success)
        assertEquals(RendicionEntity.ESTADO_APROBADA, (updated as ApiResult.Success).data.estado)

        // 5. TeqRuta
        val teqRuta = remote.obtenerUltimoTrasladoTeqRuta(1)
        assertTrue(teqRuta is ApiResult.Success)
        assertEquals(4800.0, (teqRuta as ApiResult.Success).data.peajeClp, 0.001)
        assertEquals(22500.0, teqRuta.data.combustibleClp, 0.001)

        // 6. Exportación ERP y actualización de estado en store Mock
        val erp = remote.exportarLoteErp(
            ErpExportRequestDto(
                codigoPagoErp = "PAG-2026-0099",
                rendicionIds = listOf(rendicionDto.id),
                montoTotalClp = 15000.0
            )
        )
        assertTrue(erp is ApiResult.Success)
        assertEquals("PROCESADO_OK", (erp as ApiResult.Success).data.estadoErp)
        assertEquals(1, erp.data.cantidadProcesada)

        // 7. Registro y eliminación de gasto + filtrado por rol en MockInterceptor
        val gastoCreado = remote.registrarGasto(
            rendicionId = rendicionDto.id,
            gasto = GastoDto(
                rendicionId = rendicionDto.id,
                rutProveedor = "76.123.456-7",
                folioBoleta = "77441",
                fechaGastoMillis = 1_700_000_000_000L,
                categoria = GastoEntity.CAT_ALIMENTACION,
                moneda = GastoEntity.MONEDA_CLP,
                montoOriginal = 12500.0,
                montoConvertidoClp = 12500.0
            )
        )
        assertTrue(gastoCreado is ApiResult.Success)
        val idGastoMock = (gastoCreado as ApiResult.Success).data.id

        val listaFinanzas = remote.obtenerRendiciones(rol = "FINANZAS")
        assertTrue(listaFinanzas is ApiResult.Success)
        val rendicionesFinanzas = (listaFinanzas as ApiResult.Success).data
        assertTrue(rendicionesFinanzas.all { it.estado == "APROBADA" || it.estado == "PAGADA_ERP" })
        val rendicionActualizadaMock = rendicionesFinanzas.first { it.id == rendicionDto.id }
        assertEquals(RendicionEntity.ESTADO_PAGADA_ERP, rendicionActualizadaMock.estado)
        assertEquals(12500.0, rendicionActualizadaMock.montoTotalClp, 0.001)

        val eliminado = remote.eliminarGasto(rendicionDto.id, idGastoMock)
        assertTrue(eliminado is ApiResult.Success)
    }
}
