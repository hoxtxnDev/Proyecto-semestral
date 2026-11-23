package cl.duoc.teqgastos.ui.screens.api

import androidx.lifecycle.viewModelScope
import cl.duoc.teqgastos.data.local.entities.RendicionEntity
import cl.duoc.teqgastos.data.remote.api.MindicadorApiService
import cl.duoc.teqgastos.data.remote.api.TeqGastosApiService
import cl.duoc.teqgastos.data.remote.core.ApiConfig
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeConfig
import cl.duoc.teqgastos.data.remote.core.AuthInterceptor
import cl.duoc.teqgastos.data.remote.core.InMemorySessionTokenProvider
import cl.duoc.teqgastos.data.remote.core.RetrofitClientFactory
import cl.duoc.teqgastos.data.remote.core.StaticNetworkMonitor
import cl.duoc.teqgastos.data.remote.datasource.IndicadoresRemoteDataSource
import cl.duoc.teqgastos.data.remote.datasource.TeqGastosRemoteDataSource
import cl.duoc.teqgastos.data.remote.mock.TeqGastosMockInterceptor
import cl.duoc.teqgastos.data.repository.FakeTeqGastosDao
import cl.duoc.teqgastos.data.repository.TeqGastosRepository
import cl.duoc.teqgastos.utils.MainDispatcherRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Pruebas unitarias para [ApiConfigViewModel] verificando la unificación de la app hacia **ngrok**,
 * el cambio de modo Mock <-> Servidor Real, health-check `/health`, tasas en vivo y sincronización global.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ApiConfigViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var server: MockWebServer
    private lateinit var fakeDao: FakeTeqGastosDao
    private lateinit var repository: TeqGastosRepository
    private lateinit var viewModel: ApiConfigViewModel

    @Before
    fun setUp() {
        ApiRuntimeConfig.resetDefaults()
        server = MockWebServer()
        server.start()

        fakeDao = FakeTeqGastosDao()
        val tokenProvider = InMemorySessionTokenProvider()

        val corporateClient = RetrofitClientFactory.createOkHttpClient(
            interceptors = listOf(
                RetrofitClientFactory.createDynamicBaseUrlInterceptor(),
                AuthInterceptor(tokenProvider),
                TeqGastosMockInterceptor()
            ),
            enableLogging = false
        )
        val publicClient = RetrofitClientFactory.createOkHttpClient(enableLogging = false)

        val teqApi = RetrofitClientFactory.createRetrofit(
            baseUrl = ApiConfig.TEQGASTOS_API_BASE_URL,
            okHttpClient = corporateClient
        ).create(TeqGastosApiService::class.java)

        val mindicadorApi = RetrofitClientFactory.createRetrofit(
            baseUrl = server.url("/").toString(),
            okHttpClient = publicClient
        ).create(MindicadorApiService::class.java)

        repository = TeqGastosRepository(
            dao = fakeDao,
            indicadoresRemote = IndicadoresRemoteDataSource(mindicadorApi),
            teqGastosRemote = TeqGastosRemoteDataSource(teqApi),
            tokenProvider = tokenProvider,
            networkMonitor = StaticNetworkMonitor(true)
        )
        viewModel = ApiConfigViewModel(repository)
    }

    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        ApiRuntimeConfig.resetDefaults()
        server.shutdown()
    }

    @Test
    fun onBackendUrlInputChange_validaFormatoUrlNgrok() {
        viewModel.onBackendUrlInputChange("invalido")
        assertNotNull(viewModel.uiState.value.backendUrlError)

        viewModel.onBackendUrlInputChange("https://teqmed-demo.ngrok-free.app/api/v1/")
        assertNull(viewModel.uiState.value.backendUrlError)
    }

    @Test
    fun aplicarUrlNgrokYProbar_conectaAlServidorRemotoYActualizaEstado() = runTest {
        val ngrokSimulado = server.url("/api/v1/").toString()
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"status":"UP","service":"TeqGastos ngrok","version":"1.0.0","mode":"NGROK","timestamp":1700000000000}"""
            )
        )

        viewModel.onBackendUrlInputChange(ngrokSimulado)
        viewModel.aplicarUrlNgrokYProbar()

        val state = withContext(Dispatchers.Default) {
            withTimeout(5_000L) {
                viewModel.uiState.first { !it.isTestingHealth && it.healthStatusOk != null }
            }
        }
        assertFalse("Debe desactivar modo Mock al aplicar ngrok", state.useMockBackend)
        assertEquals(true, state.healthStatusOk)
        assertTrue(state.healthMessage!!.contains("UP"))

        val req = server.takeRequest()
        assertEquals("/api/v1/health", req.path)
        assertEquals("true", req.getHeader("ngrok-skip-browser-warning"))
    }

    @Test
    fun actualizarTasasEnVivo_actualizaEstadoConValoresDeMindicador() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"fecha":"2026-11-23","uf":{"valor":38600.0,"fecha":"2026-11-23"},"dolar":{"valor":980.0,"fecha":"2026-11-23"}}"""
            )
        )

        viewModel.actualizarTasasEnVivo()

        val state = withContext(Dispatchers.Default) {
            withTimeout(5_000L) {
                viewModel.uiState.first { !it.isRefreshingRates && it.syncMessage != null }
            }
        }
        assertEquals(38600.0, state.tasasCambio.valorUfClp, 0.001)
        assertEquals(980.0, state.tasasCambio.valorUsdClp, 0.001)
        assertTrue(state.tasasCambio.esEnVivo)
        assertTrue(state.syncMessage!!.contains("mindicador.cl"))
    }

    @Test
    fun sincronizarTodoConServidor_enModoMockEmpujaRendicionesPendientes() = runTest {
        ApiRuntimeConfig.setUseMockBackend(true)
        fakeDao.insertarRendicion(
            RendicionEntity(
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                syncStatus = RendicionEntity.SYNC_PENDIENTE
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"fecha":"2026-11-23","uf":{"valor":38400.0},"dolar":{"valor":960.0}}"""
            )
        )

        viewModel.sincronizarTodoConServidor()

        val state = withContext(Dispatchers.Default) {
            withTimeout(5_000L) {
                viewModel.uiState.first { !it.isSyncing && it.syncMessage != null }
            }
        }
        assertNotNull(state.syncMessage)
        assertTrue(state.syncMessage!!.contains("1 enviada(s)"))
    }
}
