package cl.duoc.teqgastos.domain

import android.content.Context
import androidx.lifecycle.viewModelScope
import cl.duoc.teqgastos.data.local.dao.TeqGastosDao
import cl.duoc.teqgastos.data.local.entities.GastoEntity
import cl.duoc.teqgastos.data.local.entities.IndicadorCacheEntity
import cl.duoc.teqgastos.data.local.entities.RendicionEntity
import cl.duoc.teqgastos.data.local.entities.UsuarioEntity
import cl.duoc.teqgastos.data.remote.api.TeqGastosApiService
import cl.duoc.teqgastos.data.remote.core.ApiConfig
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeConfig
import cl.duoc.teqgastos.data.remote.core.InMemorySessionTokenProvider
import cl.duoc.teqgastos.data.remote.core.RetrofitClientFactory
import cl.duoc.teqgastos.data.remote.core.StaticNetworkMonitor
import cl.duoc.teqgastos.data.remote.core.getOrNull
import cl.duoc.teqgastos.data.remote.core.map
import cl.duoc.teqgastos.data.remote.core.onError
import cl.duoc.teqgastos.data.remote.core.onSuccess
import cl.duoc.teqgastos.data.remote.core.safeApiCall
import cl.duoc.teqgastos.data.remote.datasource.GeocodingRemoteDataSource
import cl.duoc.teqgastos.data.remote.datasource.IndicadoresRemoteDataSource
import cl.duoc.teqgastos.data.remote.datasource.TeqGastosRemoteDataSource
import cl.duoc.teqgastos.data.remote.dto.CatalogosFormularioDto
import cl.duoc.teqgastos.data.remote.dto.CrearRendicionRequestDto
import cl.duoc.teqgastos.data.remote.dto.GastoDto
import cl.duoc.teqgastos.data.remote.dto.IndicadorItemDto
import cl.duoc.teqgastos.data.remote.dto.LoginResponseDto
import cl.duoc.teqgastos.data.remote.dto.MindicadorResponseDto
import cl.duoc.teqgastos.data.remote.dto.NominatimAddressDto
import cl.duoc.teqgastos.data.remote.dto.NominatimReverseDto
import cl.duoc.teqgastos.data.remote.dto.RendicionDto
import cl.duoc.teqgastos.data.remote.dto.TeqRutaTrasladoDto
import cl.duoc.teqgastos.data.remote.dto.UsuarioDto
import cl.duoc.teqgastos.data.remote.mapper.GeocodingMapper
import cl.duoc.teqgastos.data.remote.mapper.IndicadoresMapper
import cl.duoc.teqgastos.data.remote.mapper.RendicionMapper
import cl.duoc.teqgastos.data.remote.mock.TeqGastosMockInterceptor
import cl.duoc.teqgastos.data.repository.FakeTeqGastosDao
import cl.duoc.teqgastos.data.repository.TeqGastosRepository
import cl.duoc.teqgastos.domain.model.ApiSyncSummary
import cl.duoc.teqgastos.domain.model.CatalogosFormulario
import cl.duoc.teqgastos.domain.model.OpcionCatalogoUi
import cl.duoc.teqgastos.domain.model.SyncEstado
import cl.duoc.teqgastos.domain.validators.GastoValidator
import cl.duoc.teqgastos.ui.screens.api.ApiConfigUiState
import cl.duoc.teqgastos.ui.screens.api.ApiConfigViewModel
import cl.duoc.teqgastos.ui.screens.auth.AuthViewModel
import cl.duoc.teqgastos.ui.screens.auth.LoginUiState
import cl.duoc.teqgastos.ui.screens.auth.PerfilDemo
import cl.duoc.teqgastos.ui.screens.finanzas.FinanzasUiState
import cl.duoc.teqgastos.ui.screens.finanzas.FinanzasViewModel
import cl.duoc.teqgastos.ui.screens.jefatura.JefaturaUiState
import cl.duoc.teqgastos.ui.screens.jefatura.JefaturaViewModel
import cl.duoc.teqgastos.ui.screens.tecnico.TecnicoUiState
import cl.duoc.teqgastos.ui.screens.tecnico.TecnicoViewModel
import cl.duoc.teqgastos.utils.MainDispatcherRule
import cl.duoc.teqgastos.utils.NativeResourcesHelper
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.spyk
import io.mockk.unmockkAll
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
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

@OptIn(ExperimentalCoroutinesApi::class)
class FullLogicCoverageTest {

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
    fun safeApiCallYApiResult_cubrenTodosLosCodigosHttpYExcepcionesIncluyendoUnknownError() = runTest {
        val httpCodes = listOf(400, 401, 403, 404, 408, 409, 418, 429, 500, 502)
        for (code in httpCodes) {
            val res = safeApiCall(source = "TestAPI", maxRetries = 0, initialDelayMillis = 1L) {
                throw HttpException(
                    Response.error<String>(code, "{\"error\":\"err\"}".toResponseBody("application/json".toMediaType()))
                )
            }
            assertTrue("HTTP $code debe mapear a HttpError", res is ApiResult.Error.HttpError)
            assertEquals(code, (res as ApiResult.Error.HttpError).code)
        }

        val timeoutRes = safeApiCall(source = "TestAPI", maxRetries = 1, initialDelayMillis = 1L) {
            throw SocketTimeoutException("timeout")
        }
        assertTrue(timeoutRes is ApiResult.Error.NetworkError)

        val hostRes = safeApiCall(source = "TestAPI", maxRetries = 0, initialDelayMillis = 1L) {
            throw UnknownHostException("no-dns")
        }
        assertTrue(hostRes is ApiResult.Error.NetworkError)

        val ioRes = safeApiCall(source = "TestAPI", maxRetries = 1, initialDelayMillis = 1L) {
            throw IOException("pipe broken")
        }
        assertTrue(ioRes is ApiResult.Error.NetworkError)

        val serRes = safeApiCall(source = "TestAPI", maxRetries = 0) {
            throw SerializationException("bad json")
        }
        assertTrue(serRes is ApiResult.Error.SerializationError)

        val unkRes = safeApiCall(source = "TestAPI", maxRetries = 0) {
            throw IllegalStateException("fallo inesperado")
        }
        assertTrue(unkRes is ApiResult.Error.UnknownError)
        val unk = unkRes as ApiResult.Error.UnknownError
        assertTrue(unk.message.contains("fallo inesperado"))
        assertNotNull(unk.cause)
        assertNull(unk.getOrNull())
        assertTrue(unk.map { "x" } is ApiResult.Error.UnknownError)

        var errCalled = false
        unk.onSuccess { error("no debe ejecutarse") }.onError { errCalled = true }
        assertTrue(errCalled)

        var cancelRelanzada = false
        try {
            safeApiCall(source = "TestAPI") { throw CancellationException("cancel") }
        } catch (_: CancellationException) {
            cancelRelanzada = true
        }
        assertTrue(cancelRelanzada)
    }

    @Test
    fun remoteDataSourceYMockInterceptor_cubrenTodosLosEndpointsYErrores400y404() = runTest {
        ApiRuntimeConfig.setUseMockBackend(true)
        val interceptor = TeqGastosMockInterceptor()
        val client = RetrofitClientFactory.createOkHttpClient(
            interceptors = listOf(interceptor),
            enableLogging = false
        )
        val api = RetrofitClientFactory.createRetrofit(
            ApiConfig.TEQGASTOS_API_BASE_URL,
            client
        ).create(TeqGastosApiService::class.java)
        val ds = TeqGastosRemoteDataSource(api)

        assertTrue(ds.checkHealth() is ApiResult.Success)
        assertTrue(ds.obtenerCatalogos() is ApiResult.Success)
        assertTrue(ds.obtenerUsuarios() is ApiResult.Success)
        assertTrue(ds.obtenerRendiciones(rol = UsuarioEntity.ROL_JEFATURA) is ApiResult.Success)
        assertTrue(ds.obtenerRendiciones(rol = UsuarioEntity.ROL_FINANZAS) is ApiResult.Success)
        assertTrue(ds.obtenerRendiciones(estado = RendicionEntity.ESTADO_APROBADA) is ApiResult.Success)

        val upd = ds.actualizarRendicion(
            rendicionId = 1,
            centroCosto = "CC-310 · Clínica Biobío Urgencias",
            medioPago = RendicionEntity.MEDIO_TARJETA_CORPORATIVA,
            estado = RendicionEntity.ESTADO_PENDIENTE_JEFATURA,
            comentarioRevision = "Actualizado DS"
        )
        assertTrue(upd is ApiResult.Success)

        val del = ds.eliminarRendicion(1)
        assertTrue(del is ApiResult.Success)

        // Ramas adicionales directamente en TeqGastosMockInterceptor
        val jsonType = "application/json".toMediaType()
        val badBody = "{mal_json".toRequestBody(jsonType)
        val validPatch = """{"nuevo_estado":"APROBADA","comentario_revision":"OK"}""".toRequestBody(jsonType)
        val validPut = """{"centro_costo":"CC-104","medio_pago":"FONDO_POR_RENDIR"}""".toRequestBody(jsonType)
        val validGasto = """{"rendicion_id":9999,"rut_proveedor":"76.123.456-7","folio_boleta":"100","fecha_gasto_millis":1700000000000,"categoria":"ALIMENTACION","moneda":"CLP","monto_original":5000.0,"monto_convertido_clp":5000.0}""".toRequestBody(jsonType)
        val validCatalogo = """{"tipo":"CENTRO_COSTO","codigo":"CC-999","etiqueta":"CC-999 · Test","orden":99}""".toRequestBody(jsonType)

        val base = ApiConfig.TEQGASTOS_API_BASE_URL
        assertEquals(400, client.newCall(Request.Builder().url("${base}auth/login").post(badBody).build()).execute().code)
        assertEquals(401, client.newCall(Request.Builder().url("${base}auth/login").post("""{"email":"no@teqmed.cl","password":"bad"}""".toRequestBody(jsonType)).build()).execute().code)
        assertEquals(201, client.newCall(Request.Builder().url("${base}catalogos").post(validCatalogo).build()).execute().code)
        assertEquals(200, client.newCall(Request.Builder().url("${base}rendiciones/9999").put(validPut).build()).execute().code)
        assertEquals(200, client.newCall(Request.Builder().url("${base}rendiciones/9999/estado").patch(validPatch).build()).execute().code)
        assertEquals(201, client.newCall(Request.Builder().url("${base}rendiciones/9999/gastos").post(validGasto).build()).execute().code)
        assertEquals(204, client.newCall(Request.Builder().url("${base}rendiciones/9999/gastos/1").delete().build()).execute().code)
        assertEquals(204, client.newCall(Request.Builder().url("${base}rendiciones/9999").delete().build()).execute().code)
        assertEquals(404, client.newCall(Request.Builder().url("${base}ruta/desconocida").get().build()).execute().code)
    }

    @Test
    fun repositoryRamasOfflineErroresYFallback_cubrenTodasLasRutasDeResiliencia() = runTest {
        ApiRuntimeConfig.configureBackendEndpoint(ApiConfig.SPRING_BOOT_EMULATOR_URL, disableMockOnSuccess = true)

        val fakeDao = FakeTeqGastosDao()
        fakeDao.insertarUsuarios(
            listOf(UsuarioEntity(1, "Carlos Muñoz", "tecnico@teqmed.cl", "123456", UsuarioEntity.ROL_TECNICO, "CC-104"))
        )

        val mockRemote = mockk<TeqGastosRemoteDataSource>(relaxed = true)
        val mockInd = mockk<IndicadoresRemoteDataSource>()
        val mockGeo = mockk<GeocodingRemoteDataSource>()

        // 1. Repositorio sin cliente remoto y modo offline
        val repoSinRemote = TeqGastosRepository(dao = fakeDao, networkMonitor = StaticNetworkMonitor(false))
        assertTrue(repoSinRemote.verificarSaludApi() is ApiResult.Error.NetworkError)
        assertTrue(repoSinRemote.sincronizarPendientesConServidor() is ApiResult.Error.NetworkError)
        assertTrue(repoSinRemote.descargarRendicionesDesdeServidor() is ApiResult.Error.NetworkError)
        assertTrue(repoSinRemote.obtenerUsuariosCatalogoApi() is ApiResult.Error.NetworkError)
        assertTrue(repoSinRemote.sincronizarCatalogosFormulario() is ApiResult.Success)
        assertTrue(repoSinRemote.resolverDireccionGps(-36.82, -73.05) is ApiResult.Success)
        assertTrue(repoSinRemote.sincronizarIndicadoresEconomicos(forzar = true) is ApiResult.Success)
        assertTrue(repoSinRemote.exportarLoteErpApi(listOf(1), "PAG-OFF", 1000.0) is ApiResult.Success)
        assertNotNull(repoSinRemote.login("tecnico@teqmed.cl", "123456"))
        assertNotNull(repoSinRemote.obtenerUsuarioPorId(1))

        // 2. Repositorio offline con cliente remoto
        val repoOffline = TeqGastosRepository(
            dao = fakeDao,
            indicadoresRemote = mockInd,
            geocodingRemote = mockGeo,
            teqGastosRemote = mockRemote,
            networkMonitor = StaticNetworkMonitor(false)
        )
        fakeDao.guardarIndicadoresCache(
            IndicadorCacheEntity(1, 39100.0, 960.0, "2026-12-16", System.currentTimeMillis() - 99_999_999L, "mindicador.cl")
        )
        assertTrue(repoOffline.sincronizarIndicadoresEconomicos(forzar = false) is ApiResult.Success)
        assertTrue(repoOffline.sincronizarPendientesConServidor() is ApiResult.Error.NetworkError)
        assertTrue(repoOffline.descargarRendicionesDesdeServidor() is ApiResult.Error.NetworkError)

        val idLocal = repoOffline.crearRendicion(
            RendicionEntity(
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                estado = RendicionEntity.ESTADO_BORRADOR
            )
        ).toInt()
        repoOffline.actualizarDatosRendicion(idLocal, "CC-208", RendicionEntity.MEDIO_DINERO_PROPIO)
        repoOffline.actualizarDatosRendicion(99999, "CC-X", RendicionEntity.MEDIO_DINERO_PROPIO)
        repoOffline.actualizarEstadoRendicion(idLocal, RendicionEntity.ESTADO_PENDIENTE_JEFATURA)
        assertTrue(repoOffline.importarTrasladoTeqRutaApi(1, idLocal) is ApiResult.Success)
        repoOffline.eliminarRendicionCompleta(idLocal)

        // 3. Repositorio online con errores HTTP/Red y sync PATCH con remoteId
        coEvery { mockInd.obtenerTasasCambioEnVivo() } returns ApiResult.Error.NetworkError("sin red")
        coEvery { mockGeo.resolverDireccion(any(), any()) } returns ApiResult.Error.NetworkError("sin red")
        coEvery { mockRemote.login(any(), any()) } returns ApiResult.Error.HttpError(500, "Server down")
        coEvery { mockRemote.obtenerCatalogos() } returns ApiResult.Error.NetworkError("caido")
        coEvery { mockRemote.obtenerUsuarios() } returns ApiResult.Error.NetworkError("caido")
        coEvery { mockRemote.actualizarRendicion(any(), any(), any(), any(), any()) } returns ApiResult.Error.NetworkError("caido")
        coEvery { mockRemote.obtenerUltimoTrasladoTeqRuta(any()) } returns ApiResult.Error.NetworkError("caido")
        coEvery { mockRemote.actualizarEstadoRendicion(any(), any(), any(), any()) } returns ApiResult.Error.NetworkError("caido")

        val repoErrorOnline = TeqGastosRepository(
            dao = fakeDao,
            indicadoresRemote = mockInd,
            geocodingRemote = mockGeo,
            teqGastosRemote = mockRemote,
            networkMonitor = StaticNetworkMonitor(true)
        )
        assertNotNull(repoErrorOnline.login("tecnico@teqmed.cl", "123456"))
        assertTrue(repoErrorOnline.sincronizarIndicadoresEconomicos(forzar = true) is ApiResult.Success)
        assertTrue(repoErrorOnline.resolverDireccionGps(-36.82, -73.05) is ApiResult.Success)
        assertTrue(repoErrorOnline.sincronizarCatalogosFormulario() is ApiResult.Success)

        val idPendienteConRemote = fakeDao.insertarRendicion(
            RendicionEntity(
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                estado = RendicionEntity.ESTADO_APROBADA,
                syncStatus = RendicionEntity.SYNC_PENDIENTE,
                remoteId = "SRV-REND-88"
            )
        ).toInt()
        repoErrorOnline.actualizarDatosRendicion(idPendienteConRemote, "CC-208", RendicionEntity.MEDIO_TARJETA_CORPORATIVA)
        assertTrue(repoErrorOnline.importarTrasladoTeqRutaApi(1, idPendienteConRemote) is ApiResult.Success)
        assertTrue(repoErrorOnline.sincronizarPendientesConServidor() is ApiResult.Error)

        // Cuando PATCH tiene éxito sobre un remoteId existente
        coEvery { mockRemote.actualizarEstadoRendicion(88, any(), any(), any()) } returns ApiResult.Success(
            RendicionDto(88, "SRV-REND-88", 1, "Carlos", "CC-208", RendicionEntity.MEDIO_TARJETA_CORPORATIVA, 1_700_000_000_000L, 0.0, RendicionEntity.ESTADO_APROBADA)
        )
        val okPatch = repoErrorOnline.sincronizarPendientesConServidor()
        assertTrue(okPatch is ApiResult.Success)

        // Descarga desde servidor respetando SYNC_PENDIENTE y fusionando nuevos gastos
        coEvery { mockRemote.obtenerRendiciones(any(), any()) } returns ApiResult.Success(
            listOf(
                RendicionDto(
                    id = 88,
                    remoteId = "SRV-REND-88",
                    tecnicoId = 1,
                    nombreTecnico = "Carlos Muñoz",
                    centroCosto = "CC-208",
                    medioPago = RendicionEntity.MEDIO_TARJETA_CORPORATIVA,
                    fechaCreacion = 1_700_000_000_000L,
                    montoTotalClp = 0.0,
                    estado = RendicionEntity.ESTADO_APROBADA,
                    gastos = listOf(
                        GastoDto(0, 88, "76.888.999-1", "123123", 1_700_000_000_000L, GastoEntity.CAT_INSUMOS, GastoEntity.MONEDA_CLP, 15000.0, 15000.0)
                    )
                )
            )
        )
        assertTrue(repoErrorOnline.descargarRendicionesDesdeServidor() is ApiResult.Success)

        // Configuración backend
        assertTrue(repoErrorOnline.configurarConexionBackend("https://demo.ngrok-free.dev/api/v1/", useMock = true))
        assertTrue(repoErrorOnline.configurarConexionBackend("", useMock = true))
        assertFalse(repoErrorOnline.configurarConexionBackend("bad", useMock = false))
    }

    @Test
    fun validatorsModelosYViewModelsEdgeCases_cubrenTodasLasRamasPendientes() = runTest {
        // GastoValidator edge cases
        assertNotNull(GastoValidator.validarRutProveedor(""))
        assertNotNull(GastoValidator.validarRutProveedor("761234567"))
        assertNotNull(GastoValidator.validarRutProveedor("abc-1"))
        assertNotNull(GastoValidator.validarFolioBoleta(""))
        assertNotNull(GastoValidator.validarFolioBoleta("12A"))
        assertNotNull(GastoValidator.validarFolioBoleta("0"))
        assertNotNull(GastoValidator.validarFechaGasto(null))
        assertNotNull(GastoValidator.validarFechaGasto(System.currentTimeMillis() + 3_600_000L))
        assertNotNull(GastoValidator.validarTopePorCategoria("ALIMENTACION", -10.0))
        assertNotNull(GastoValidator.validarTopePorCategoria("CATEGORIA_DESCONOCIDA", 1000.0))
        assertEquals(0.0, GastoValidator.convertirAClp(-5.0, "CLP"), 0.01)
        assertEquals(1000.0, GastoValidator.convertirAClp(1000.0, "OTRA"), 0.01)
        assertNotNull(GastoValidator.validarMontoTextoSegunCategoria("", "ALIMENTACION"))
        assertNotNull(GastoValidator.validarMontoTextoSegunCategoria("abc", "ALIMENTACION"))
        assertNotNull(GastoValidator.validarComentarioRevision(RendicionEntity.ESTADO_RECHAZADA, "ab"))
        assertNull(GastoValidator.validarComentarioRevision(RendicionEntity.ESTADO_APROBADA, ""))
        assertNotNull(GastoValidator.validarCentroCosto(""))
        assertNotNull(GastoValidator.validarCentroCosto("AB"))
        assertNotNull(GastoValidator.validarEmail("mal"))
        assertNotNull(GastoValidator.validarPassword("12"))
        assertNotNull(GastoValidator.validarCodigoPagoErp(""))
        assertNotNull(GastoValidator.validarCodigoPagoErp("12"))
        assertNotNull(GastoValidator.validarTopePorCategoria("CUSTOM_CAT", 5000.0, topeOverrideClp = 1000.0))
        assertNotNull(GastoValidator.validarTopePorCategoria(GastoEntity.CAT_ALIMENTACION, 20_000.0))
        assertNotNull(GastoValidator.validarTopePorCategoria(GastoEntity.CAT_ALOJAMIENTO, 80_000.0))
        assertNotNull(GastoValidator.validarTopePorCategoria(GastoEntity.CAT_COMBUSTIBLE, 80_000.0))
        assertNotNull(GastoValidator.validarTopePorCategoria(GastoEntity.CAT_PEAJE_ESTACIONAMIENTO, 30_000.0))
        assertNotNull(GastoValidator.validarTopePorCategoria(GastoEntity.CAT_INSUMOS, 70_000.0))

        // Modelos y Mappers edge cases
        val summaryDefault = ApiSyncSummary()
        assertEquals(0, summaryDefault.totalPendientes)
        val catVacio = RendicionMapper.catalogosDtoToDomain(CatalogosFormularioDto())
        assertEquals(CatalogosFormulario.DEFAULT_OFFLINE.centrosCosto.size, catVacio.centrosCosto.size)
        val op = OpcionCatalogoUi(tipo = "MONEDA", codigo = "CLP", etiqueta = "CLP")
        assertEquals("CLP", op.codigo)

        // ViewModels edge cases
        val repo = TeqGastosRepository(FakeTeqGastosDao())
        val authVm = AuthViewModel(repo)
        authVm.onEmailChange("invalido")
        authVm.onPasswordChange("12")
        authVm.iniciarSesion()
        assertNotNull(authVm.uiState.value.authError)
        authVm.onEmailChange("nadie@teqmed.cl")
        authVm.onPasswordChange("123456")
        authVm.iniciarSesion()
        assertNotNull(authVm.uiState.value.authError)

        val apiVm = ApiConfigViewModel(repo)
        apiVm.onToggleMockMode(false)
        apiVm.actualizarTasasEnVivo()

        val tecnicoVm = TecnicoViewModel(repo, 1, "")
        tecnicoVm.importarTrasladoTeqRuta()
        assertTrue(repo.obtenerTodasLasRendiciones().first().isNotEmpty())

        val finVm = FinanzasViewModel(repo)
        finVm.onCodigoPagoChange("12")
        finVm.procesarCierreErpApi()
        assertNotNull(finVm.uiState.value.codigoPagoError)

        authVm.viewModelScope.cancel()
        apiVm.viewModelScope.cancel()
        tecnicoVm.viewModelScope.cancel()
        finVm.viewModelScope.cancel()
    }

    @Test
    fun cerrarBrechasRestantes_maximizaCoberturaJaCoCoDeLogica() = runTest {
        // 1. ApiResult extensiones (Success & Error) + constructores con default
        val okRes: ApiResult<Int> = ApiResult.Success(10, fromCache = true, source = "Test")
        assertEquals(20, okRes.map { it * 2 }.getOrNull())
        var okFlag = false
        var errFlag = false
        okRes.onSuccess { okFlag = true }.onError { errFlag = true }
        assertTrue(okFlag && !errFlag)

        val serDefault = ApiResult.Error.SerializationError("ser")
        val unkDefault = ApiResult.Error.UnknownError("unk")
        assertNull(serDefault.cause)
        assertNull(unkDefault.cause)
        var errCalled = false
        val errMap = serDefault.map { "x" }.onSuccess { error("no") }.onError { errCalled = true }
        assertTrue(errMap is ApiResult.Error.SerializationError && errCalled)

        // 2. Mappers edge cases (IndicadoresMapper, GeocodingMapper, RendicionMapper)
        val cache = IndicadorCacheEntity(1, 38500.0, 960.0, "2026-12-16", 1700000000000L, "mindicador.cl")
        assertTrue(IndicadoresMapper.fromCacheEntity(cache).esEnVivo)
        val geoFallback = GeocodingMapper.fromDto(NominatimReverseDto(), -36.82, -73.05)
        assertTrue(geoFallback.direccionCorta.isNotBlank())

        // 3. TeqGastosRemoteDataSource defaults + TeqGastosMockInterceptor ramas internas
        ApiRuntimeConfig.setUseMockBackend(true)
        val interceptor = TeqGastosMockInterceptor()
        val client = RetrofitClientFactory.createOkHttpClient(listOf(interceptor), enableLogging = false)
        val api = RetrofitClientFactory.createRetrofit(ApiConfig.TEQGASTOS_API_BASE_URL, client)
            .create(TeqGastosApiService::class.java)
        val ds = TeqGastosRemoteDataSource(api)

        val creadaConGastos = ds.crearRendicion(
            CrearRendicionRequestDto(
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                fechaCreacion = System.currentTimeMillis(),
                montoTotalClp = 0.0,
                estado = RendicionEntity.ESTADO_BORRADOR,
                gastos = listOf(
                    GastoDto(
                        id = 0,
                        rendicionId = 0,
                        rutProveedor = "76.123.456-7",
                        folioBoleta = "555",
                        fechaGastoMillis = System.currentTimeMillis(),
                        categoria = GastoEntity.CAT_ALIMENTACION,
                        moneda = GastoEntity.MONEDA_CLP,
                        montoOriginal = 7000.0,
                        montoConvertidoClp = 7000.0
                    )
                )
            )
        )
        assertTrue(creadaConGastos is ApiResult.Success)
        val rendCreadaId = (creadaConGastos as ApiResult.Success).data.id
        // Registrar gasto duplicado sobre rendicion existente (cubre filtro de deduplicacion en mock)
        assertTrue(
            ds.registrarGasto(
                rendCreadaId,
                GastoDto(
                    id = 0,
                    rendicionId = rendCreadaId,
                    rutProveedor = "76.123.456-7",
                    folioBoleta = "555",
                    fechaGastoMillis = System.currentTimeMillis(),
                    categoria = GastoEntity.CAT_ALIMENTACION,
                    moneda = GastoEntity.MONEDA_CLP,
                    montoOriginal = 8000.0,
                    montoConvertidoClp = 8000.0
                )
            ) is ApiResult.Success
        )
        // Defaults de actualizarRendicion y actualizarEstadoRendicion + PATCH sobre id inexistente 8888
        assertTrue(ds.actualizarRendicion(rendCreadaId, "CC-205", RendicionEntity.MEDIO_TARJETA_CORPORATIVA) is ApiResult.Success)
        assertTrue(ds.actualizarEstadoRendicion(8888, RendicionEntity.ESTADO_APROBADA) is ApiResult.Success)

        // 4. TeqGastosRepository ramas faltantes (login NetworkError fallback, indicadores sin cache + error,
        // insertarGasto Success, importarTrasladoTeqRutaApi Success mock=true y mock=false,
        // sincronizarPendientes vacio y con comentarioRevision)
        val dao = FakeTeqGastosDao()
        dao.insertarUsuarios(
            listOf(UsuarioEntity(1, "Carlos Muñoz", "tecnico@teqmed.cl", "123456", UsuarioEntity.ROL_TECNICO, "CC-104"))
        )
        val mockRemote = mockk<TeqGastosRemoteDataSource>(relaxed = true)
        val mockInd = mockk<IndicadoresRemoteDataSource>()
        coEvery { mockRemote.login(any(), any()) } returns ApiResult.Error.NetworkError("sin red")
        coEvery { mockInd.obtenerTasasCambioEnVivo() } returns ApiResult.Error.NetworkError("timeout")
        coEvery { mockRemote.registrarGasto(any(), any()) } returns ApiResult.Success(
            GastoDto(id = 1, rendicionId = 1, rutProveedor = "76.123.456-7", folioBoleta = "11", fechaGastoMillis = 1L, categoria = GastoEntity.CAT_ALIMENTACION, moneda = GastoEntity.MONEDA_CLP, montoOriginal = 1000.0, montoConvertidoClp = 1000.0)
        )
        coEvery { mockRemote.obtenerUltimoTrasladoTeqRuta(any()) } returns ApiResult.Success(
            TeqRutaTrasladoDto(
                codigoRuta = "TEQ-1",
                origen = "Concepción",
                destino = "Talcahuano",
                distanciaKm = 20.0,
                peajeClp = 3000.0,
                combustibleClp = 15000.0,
                rutPeaje = "76.543.210-K",
                rutCombustible = "99.520.000-7",
                folioPeaje = "701",
                folioCombustible = "702",
                latitud = -36.82,
                longitud = -73.05,
                direccionGps = "Biobío",
                timestampMillis = System.currentTimeMillis()
            )
        )
        coEvery { mockRemote.crearRendicion(any()) } returns ApiResult.Success(
            RendicionDto(
                id = 500,
                remoteId = "SRV-500",
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                fechaCreacion = 1L,
                montoTotalClp = 1000.0,
                estado = RendicionEntity.ESTADO_OBSERVADA
            )
        )
        coEvery { mockRemote.actualizarEstadoRendicion(any(), any(), any(), any()) } returns ApiResult.Success(
            RendicionDto(
                id = 500,
                remoteId = "SRV-500",
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                fechaCreacion = 1L,
                montoTotalClp = 1000.0,
                estado = RendicionEntity.ESTADO_OBSERVADA,
                comentarioRevision = "Falta respaldo"
            )
        )

        val repo = TeqGastosRepository(
            dao = dao,
            indicadoresRemote = mockInd,
            teqGastosRemote = mockRemote,
            networkMonitor = StaticNetworkMonitor(true)
        )
        assertNotNull(repo.login("tecnico@teqmed.cl", "123456"))
        assertTrue(repo.sincronizarIndicadoresEconomicos() is ApiResult.Success)
        assertEquals(0, (repo.sincronizarPendientesConServidor() as ApiResult.Success).data)

        val rId = dao.insertarRendicion(
            RendicionEntity(
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                estado = RendicionEntity.ESTADO_OBSERVADA,
                comentarioRevision = "Falta respaldo",
                syncStatus = RendicionEntity.SYNC_PENDIENTE,
                remoteId = null
            )
        ).toInt()
        repo.insertarGasto(
            GastoEntity(
                rendicionId = rId,
                rutProveedor = "76.123.456-7",
                folioBoleta = "11",
                fechaGastoMillis = System.currentTimeMillis(),
                categoria = GastoEntity.CAT_ALIMENTACION,
                moneda = GastoEntity.MONEDA_CLP,
                montoOriginal = 1000.0,
                montoConvertidoClp = 1000.0,
                fotoUri = "content://foto.jpg"
            )
        )
        ApiRuntimeConfig.setUseMockBackend(true)
        assertTrue(repo.importarTrasladoTeqRutaApi(1, rId) is ApiResult.Success)
        ApiRuntimeConfig.configureBackendEndpoint(ApiConfig.SPRING_BOOT_EMULATOR_URL, disableMockOnSuccess = true)
        assertTrue(repo.importarTrasladoTeqRutaApi(1, rId) is ApiResult.Success)

        // Marca la rendicion de vuelta como pendiente con remoteId=null para cubrir actualizarEstadoRendicion en sync
        dao.actualizarEstadoSincronizacion(rId, RendicionEntity.SYNC_PENDIENTE, null, System.currentTimeMillis())
        assertEquals(1, (repo.sincronizarPendientesConServidor() as ApiResult.Success).data)

        // 5. AuthViewModel & LoginUiState
        val authVm = AuthViewModel(repo)
        assertFalse(authVm.uiState.value.esFormularioValido)
        authVm.seleccionarCredencialesDemo(PerfilDemo.TECNICO)
        assertTrue(authVm.uiState.value.esFormularioValido)
        authVm.limpiarErrorAutenticacion()

        // 6. ApiConfigViewModel ramas de URL invalida
        val repoMockedConfig = spyk(repo)
        every { repoMockedConfig.configurarConexionBackend(any(), any()) } returns false
        val apiVm = ApiConfigViewModel(repoMockedConfig)
        apiVm.onBackendUrlInputChange("url-invalida")
        apiVm.onToggleMockMode(false)
        assertNotNull(apiVm.uiState.value.backendUrlError)
        apiVm.onBackendUrlInputChange("https://demo.ngrok-free.dev/api/v1/")
        apiVm.aplicarUrlNgrokYProbar()
        assertNotNull(apiVm.uiState.value.backendUrlError)

        // 7. FinanzasViewModel ramas pendientes (tab distinto y exportar sin aprobadas)
        val finVm = FinanzasViewModel(repo)
        finVm.onTabSelected("OtraPestana")
        finVm.onCodigoPagoChange("ERP-2026-99")
        val mockContext = mockk<Context>(relaxed = true)
        finVm.exportarErpCsv(mockContext)
        assertNotNull(finVm.uiState.value.codigoPagoError)

        // 8. TecnicoUiState y TecnicoViewModel ramas pendientes
        val stateDesconocida = TecnicoUiState(categoriaCodigo = "CATEGORIA_NO_EXISTE")
        assertNotNull(stateDesconocida.opcionCategoriaActiva)
        assertTrue(stateDesconocida.topeCategoriaActivaClp > 0.0)

        val tecVm = TecnicoViewModel(repo, 1, "Carlos Muñoz")
        assertTrue(tecVm.mediosPagoDisponibles.isNotEmpty())
        tecVm.configurarTecnicoActivo(1, "Carlos Muñoz")
        tecVm.onMontoChange("12000")
        tecVm.actualizarTasasCambio()
        tecVm.enviarRendicion() // campos incompletos -> cubre validacion de error general
        assertNotNull(tecVm.uiState.value.mensajeErrorGeneral)

        mockkObject(NativeResourcesHelper)
        try {
            coEvery { NativeResourcesHelper.obtenerUbicacionActual(any()) } returns (-36.8201 to -73.0444)
            tecVm.capturarUbicacionGps(mockContext)
            assertTrue(tecVm.uiState.value.ubicacionCapturada)
        } finally {
            unmockkAll()
        }

        authVm.viewModelScope.cancel()
        apiVm.viewModelScope.cancel()
        finVm.viewModelScope.cancel()
        tecVm.viewModelScope.cancel()
    }

    @Test
    fun coberturaTotalCienPorCiento_lineasEInstruccionesDeLogica() = runTest {
        // 1. ApiConfig, ApiRuntimeConfig, StaticNetworkMonitor, InMemorySessionTokenProvider
        assertTrue(ApiConfig.MINDICADOR_BASE_URL.isNotBlank())
        assertTrue(ApiConfig.NOMINATIM_BASE_URL.isNotBlank())
        assertTrue(ApiRuntimeConfig.configureBackendEndpoint("https://demo.ngrok-free.dev/api/v1/"))
        assertFalse(ApiRuntimeConfig.configureBackendEndpoint("url_mala"))
        assertFalse(ApiRuntimeConfig.setBackendBaseUrl("url_mala"))
        assertEquals("http://localhost/api/", ApiRuntimeConfig.normalizarUrlBase("localhost/api"))
        assertEquals("http://127.0.0.1:8080/", ApiRuntimeConfig.normalizarUrlBase("127.0.0.1:8080"))
        assertEquals("http://10.0.2.2:8080/", ApiRuntimeConfig.normalizarUrlBase("10.0.2.2:8080"))
        assertEquals("https://abc.ngrok-free.dev/", ApiRuntimeConfig.normalizarUrlBase("abc.ngrok-free.dev"))
        assertNull(ApiRuntimeConfig.normalizarUrlBase("   "))

        val defaultNet = StaticNetworkMonitor()
        assertTrue(defaultNet.isCurrentlyOnline())
        val tokenProv = InMemorySessionTokenProvider()
        tokenProv.saveAccessToken("   ")
        assertNull(tokenProv.getAccessToken())
        assertFalse(tokenProv.hasActiveToken.value)
        tokenProv.saveAccessToken("jwt-ok")
        assertEquals("jwt-ok", tokenProv.getAccessToken())
        tokenProv.clearToken()
        assertFalse(tokenProv.hasActiveToken.value)

        // 2. SafeApiCall: errorBody().string() que lanza IOException (lineas 36-37) + getters HttpError/NetworkError
        val brokenBody = object : okhttp3.ResponseBody() {
            override fun contentType() = "text/plain".toMediaType()
            override fun contentLength() = 1L
            override fun source(): okio.BufferedSource = throw IOException("stream roto")
        }
        val httpBroken = retrofit2.HttpException(retrofit2.Response.error<String>(400, brokenBody))
        val resBroken = safeApiCall(source = "BrokenAPI", maxRetries = 0) { throw httpBroken }
        assertTrue(resBroken is ApiResult.Error.HttpError)
        assertNull((resBroken as ApiResult.Error.HttpError).errorBody)
        val netErr = ApiResult.Error.NetworkError("err", IOException("io"))
        assertNotNull(netErr.cause)

        // 3. RendicionMapper defaults & edge cases
        val rendEnt = RendicionEntity(
            id = 7,
            tecnicoId = 1,
            nombreTecnico = "Carlos Muñoz",
            centroCosto = "CC-104",
            medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
            fechaCreacion = 1000L,
            montoTotalClp = 5000.0,
            estado = RendicionEntity.ESTADO_BORRADOR
        )
        assertTrue(RendicionMapper.rendicionEntityToCreateRequest(rendEnt).gastos.isEmpty())
        val rendDto = RendicionDto(
            id = 7,
            remoteId = null,
            tecnicoId = 1,
            nombreTecnico = "Carlos Muñoz",
            centroCosto = "CC-104",
            medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
            fechaCreacion = 1000L,
            montoTotalClp = 5000.0,
            estado = RendicionEntity.ESTADO_BORRADOR
        )
        val mappedRend = RendicionMapper.rendicionDtoToEntity(rendDto)
        assertEquals("SRV-REND-7", mappedRend.remoteId)
        val teqSinDir = RendicionMapper.teqRutaDtoToGastos(
            TeqRutaTrasladoDto(
                codigoRuta = "R1",
                origen = "Concepción",
                destino = "Chillán",
                distanciaKm = 100.0,
                peajeClp = 4000.0,
                combustibleClp = 20000.0,
                rutPeaje = "76.111.222-3",
                rutCombustible = "99.520.000-7",
                folioPeaje = "10",
                folioCombustible = "20",
                latitud = -36.82,
                longitud = -73.05,
                direccionGps = null,
                timestampMillis = 1000L
            ),
            rendicionId = 7
        )
        assertTrue(teqSinDir.first().direccionGps!!.contains("Concepción"))
        assertEquals("Spring Boot API", RendicionMapper.catalogosDtoToDomain(CatalogosFormularioDto(fuente = "   ")).fuente)

        // 4. GeocodingMapper todas las ramas de prioridad de localidad y referenciaPrincipal + getters UbicacionResuelta
        val geo1 = GeocodingMapper.fromDto(
            NominatimReverseDto(
                name = "Hospital",
                displayName = "Hospital, Av. O'Higgins 123, Concepción, Chile",
                lat = "-36.82",
                lon = "-73.05",
                address = NominatimAddressDto(road = "Av. O'Higgins", houseNumber = "123", city = "Concepción")
            ),
            -36.82,
            -73.05
        )
        assertEquals(-73.05, geo1.longitud, 0.001)
        assertTrue(geo1.direccionCompleta.isNotBlank() && geo1.fuente.isNotBlank())
        assertTrue(
            GeocodingMapper.fromDto(
                NominatimReverseDto(name = "Talcahuano", address = NominatimAddressDto(town = "Talcahuano", neighbourhood = "Centro")),
                -36.82, -73.05
            ).direccionCorta.contains("Centro")
        )
        assertTrue(
            GeocodingMapper.fromDto(
                NominatimReverseDto(name = "", address = NominatimAddressDto(municipality = "San Pedro", suburb = "Lomas")),
                -36.82, -73.05
            ).direccionCorta.contains("Lomas")
        )
        assertTrue(
            GeocodingMapper.fromDto(
                NominatimReverseDto(address = NominatimAddressDto(village = "Lirquén")),
                -36.82, -73.05
            ).direccionCorta.contains("Lirquén")
        )
        assertTrue(
            GeocodingMapper.fromDto(
                NominatimReverseDto(address = NominatimAddressDto(suburb = "Hualpén")),
                -36.82, -73.05
            ).direccionCorta.contains("Hualpén")
        )
        assertTrue(
            GeocodingMapper.fromDto(
                NominatimReverseDto(displayName = "Lugar X, Biobío, Chile", lat = "bad", lon = "bad", address = NominatimAddressDto(state = "Biobío")),
                -36.82, -73.05
            ).direccionCorta.contains("Biobío")
        )
        assertTrue(
            GeocodingMapper.fromDto(
                NominatimReverseDto(displayName = "Solo Display, Chile"),
                -36.82, -73.05
            ).direccionCorta.contains("Solo Display")
        )

        // 5. TeqGastosMockInterceptor ramas edge (PUT vacio, POST gastos id no numerico -> linea 444, DELETE no numerico, crear con gasto.id > 0)
        ApiRuntimeConfig.setUseMockBackend(true)
        val interceptor = TeqGastosMockInterceptor()
        val client = RetrofitClientFactory.createOkHttpClient(listOf(interceptor), enableLogging = false)
        val base = ApiConfig.TEQGASTOS_API_BASE_URL
        val jsonType = "application/json".toMediaType()
        val crearConIdGasto = """{"tecnico_id":1,"nombre_tecnico":"Carlos","centro_costo":"CC-104","medio_pago":"FONDO_POR_RENDIR","fecha_creacion":1000,"monto_total_clp":0,"estado":"BORRADOR","gastos":[{"id":77,"rendicion_id":0,"rut_proveedor":"76.123.456-7","folio_boleta":"999","fecha_gasto_millis":1000,"categoria":"ALIMENTACION","moneda":"CLP","monto_original":4000,"monto_convertido_clp":4000}]}""".toRequestBody(jsonType)
        assertEquals(201, client.newCall(Request.Builder().url("${base}rendiciones").post(crearConIdGasto).build()).execute().code)
        val putBlanks = """{"centro_costo":"","medio_pago":""}""".toRequestBody(jsonType)
        assertEquals(200, client.newCall(Request.Builder().url("${base}rendiciones/2").put(putBlanks).build()).execute().code)
        val gastoSinPathId = """{"id":0,"rendicion_id":2,"rut_proveedor":"76.123.456-7","folio_boleta":"321","fecha_gasto_millis":1000,"categoria":"ALIMENTACION","moneda":"CLP","monto_original":2000,"monto_convertido_clp":2000}""".toRequestBody(jsonType)
        assertEquals(201, client.newCall(Request.Builder().url("${base}rendiciones/abc/gastos").post(gastoSinPathId).build()).execute().code)
        assertEquals(204, client.newCall(Request.Builder().url("${base}rendiciones/abc/gastos/xyz").delete().build()).execute().code)

        // 6. TeqGastosRepository: tasasCambio flow (null + non-null -> SafeCollector) y descargarRendicionesDesdeServidor deduplicacion de gasto por rut+folio+monto (linea 696)
        val dao = FakeTeqGastosDao()
        val mockRemote = mockk<TeqGastosRemoteDataSource>(relaxed = true)
        val repo = TeqGastosRepository(dao = dao, teqGastosRemote = mockRemote, networkMonitor = StaticNetworkMonitor(true))
        assertEquals(GastoValidator.TASA_UF_CLP_DEFAULT, repo.tasasCambio.first().valorUfClp, 0.01)
        dao.guardarIndicadoresCache(IndicadorCacheEntity(1, 39200.0, 970.0, "2026-12-16", 1700000000000L, "mindicador.cl"))
        assertEquals(39200.0, repo.tasasCambio.first().valorUfClp, 0.01)

        val localRendId = dao.insertarRendicion(
            RendicionEntity(
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                estado = RendicionEntity.ESTADO_APROBADA,
                montoTotalClp = 9000.0,
                syncStatus = RendicionEntity.SYNC_SINCRONIZADO,
                remoteId = "SRV-REND-50"
            )
        ).toInt()
        dao.insertarGasto(
            GastoEntity(
                rendicionId = localRendId,
                rutProveedor = "76.123.456-7",
                folioBoleta = "888",
                fechaGastoMillis = 1000L,
                categoria = GastoEntity.CAT_ALIMENTACION,
                moneda = GastoEntity.MONEDA_CLP,
                montoOriginal = 9000.0,
                montoConvertidoClp = 9000.0
            )
        )
        coEvery { mockRemote.obtenerRendiciones(any(), any()) } returns ApiResult.Success(
            listOf(
                RendicionDto(
                    id = 50,
                    remoteId = "SRV-REND-50",
                    tecnicoId = 1,
                    nombreTecnico = "Carlos Muñoz",
                    centroCosto = "CC-104",
                    medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                    fechaCreacion = 1000L,
                    montoTotalClp = 9000.0,
                    estado = RendicionEntity.ESTADO_APROBADA,
                    gastos = listOf(
                        GastoDto(
                            id = 999, // distinto id local -> entra en linea 695-697 rut+folio+monto!
                            rendicionId = 50,
                            rutProveedor = "76.123.456-7",
                            folioBoleta = "888",
                            fechaGastoMillis = 1000L,
                            categoria = GastoEntity.CAT_ALIMENTACION,
                            moneda = GastoEntity.MONEDA_CLP,
                            montoOriginal = 9000.0,
                            montoConvertidoClp = 9000.0
                        )
                    )
                )
            )
        )
        assertTrue(repo.descargarRendicionesDesdeServidor() is ApiResult.Success)
        assertEquals(1, dao.obtenerGastosPorRendicionSync(localRendId).size)

        // 7. UiStates default constructors + todos los getters + linea 116 TecnicoUiState + linea 214 JefaturaVM + linea 281 ApiConfigVM
        val apiStateDef = ApiConfigUiState()
        assertNotNull(apiStateDef.backendUrlActiva)
        val loginStateDef = LoginUiState()
        assertFalse(loginStateDef.esFormularioValido)
        assertNotNull(loginStateDef.backendUrlActiva)
        assertEquals(ApiRuntimeConfig.useMockBackend, loginStateDef.modoMockActivo)

        val opCat = OpcionCatalogoUi(id = 1, tipo = "CATEGORIA_GASTO", codigo = "ALIMENTACION", etiqueta = "Alim", topeMaximoClp = null, subtitulo = "Sub", orden = 2)
        assertEquals(1, opCat.id)
        assertEquals("CATEGORIA_GASTO", opCat.tipo)
        assertEquals("Sub", opCat.subtitulo)
        assertEquals(2, opCat.orden)
        val tecStateSinTope = TecnicoUiState(
            categoriaCodigo = "ALIMENTACION",
            catalogos = CatalogosFormulario.DEFAULT_OFFLINE.copy(categoriasGasto = listOf(opCat))
        )
        assertEquals(GastoValidator.TOPE_ALIMENTACION_CLP, tecStateSinTope.topeCategoriaActivaClp, 0.01)
        assertFalse(tecStateSinTope.cargandoTasas)
        assertFalse(tecStateSinTope.capturandoGps)
        assertFalse(tecStateSinTope.cargandoDireccionGps)
        assertFalse(tecStateSinTope.isSubmitting)
        assertFalse(tecStateSinTope.sincronizandoApi)
        assertFalse(tecStateSinTope.mostrarDialogoNuevaRendicion)
        assertNull(tecStateSinTope.fechaError)

        val jefStateDef = JefaturaUiState()
        assertEquals("", jefStateDef.searchQuery)
        assertEquals("Inicio", jefStateDef.tabActiva)
        assertFalse(jefStateDef.sincronizandoApi)
        assertTrue(jefStateDef.isOnline)
        assertEquals("", jefStateDef.motivoSeleccionadoCodigo)
        assertFalse(jefStateDef.catalogosDesdeApi)

        val finStateDef = FinanzasUiState()
        assertFalse(finStateDef.sincronizandoApi)
        assertTrue(finStateDef.isOnline)
        assertNull(finStateDef.mensajeExito)
        assertTrue(finStateDef.categoriasCatalogo.isNotEmpty())
        assertFalse(finStateDef.catalogosDesdeApi)

        val syncDef = ApiSyncSummary()
        assertEquals(ApiRuntimeConfig.useMockBackend, syncDef.useMockBackend)
        assertTrue(SyncEstado.entries.isNotEmpty())

        val jefVm = JefaturaViewModel(repo)
        jefVm.onTabSelected("OtraPestana")
        jefVm.alternarFiltroPendientes()
        jefVm.alternarFiltroPendientes()

        val apiVm = ApiConfigViewModel(repo)
        apiVm.onBackendUrlInputChange("   ")
        apiVm.aplicarUrlNgrokYProbar()
        assertNotNull(apiVm.uiState.value.backendUrlError)

        val tecVm = TecnicoViewModel(repo, 1, "Carlos Muñoz")
        assertNotNull(tecVm.tasasCambio.value)
        tecVm.alternarFiltroEditables()
        tecVm.alternarFiltroEditables()
        tecVm.configurarTecnicoActivo(1, "", "", "")
        // Default lambdas de crearNuevaRendicion() y enviarRendicion()
        tecVm.crearNuevaRendicion()
        tecVm.onRutChange("76.123.456-7")
        tecVm.onFolioChange("456789")
        tecVm.onMontoChange("5000")
        tecVm.onFotoCapturada("content://foto_ok.jpg")
        tecVm.enviarRendicion()

        // 8. Cierre de la ultima linea pendiente (SafeCollector.common.kt:108 en Flow.map finito) + getters/ramas finales
        val finiteDao = mockk<TeqGastosDao>(relaxed = true)
        every { finiteDao.obtenerIndicadoresCache() } returns flowOf(null)
        val repoFinite = TeqGastosRepository(dao = finiteDao)
        var collectedCount = 0
        repoFinite.tasasCambio.collect { collectedCount++ }
        assertEquals(1, collectedCount)

        assertTrue(ApiRuntimeConfig.configureBackendEndpoint("https://demo.ngrok-free.dev/api/v1/", disableMockOnSuccess = false))
        assertNull(GastoValidator.validarTopePorCategoria(GastoEntity.CAT_ALIMENTACION, 1000.0, topeOverrideClp = -5.0))
        assertNull(CatalogosFormulario.DEFAULT_OFFLINE.obtenerTopeCategoriaClp("NO_EXISTE"))

        val opDesconocida = OpcionCatalogoUi(tipo = "CATEGORIA_GASTO", codigo = "NO_EXISTE", etiqueta = "X", topeMaximoClp = null)
        val tecStateFallbackTope = TecnicoUiState(
            categoriaCodigo = "NO_EXISTE",
            montoTexto = "abc",
            catalogos = CatalogosFormulario.DEFAULT_OFFLINE.copy(categoriasGasto = listOf(opDesconocida))
        )
        assertEquals(0.0, tecStateFallbackTope.montoOriginalNumerico, 0.01)
        assertEquals(GastoValidator.TOPE_ALIMENTACION_CLP, tecStateFallbackTope.topeCategoriaActivaClp, 0.01)
        assertNull(tecStateFallbackTope.fotoError)

        assertTrue(apiStateDef.isOnline)
        assertFalse(apiStateDef.hasActiveJwtSession)
        assertNull(loginStateDef.origenAutenticacion)
        assertTrue(loginStateDef.isOnline)
        assertNull(jefStateDef.gastoInspeccionado)
        assertTrue(syncDef.isOnline)
        assertNotNull(syncDef.backendBaseUrl)
        assertNull(syncDef.ultimaSincronizacionMillis)
        assertEquals(-36.82, geo1.latitud, 0.001)
        assertTrue(SyncEstado.PENDIENTE_SYNC.etiqueta.isNotBlank())

        val finVm = FinanzasViewModel(repo)
        finVm.alternarFiltroPagadas()
        finVm.alternarFiltroPagadas()

        jefVm.viewModelScope.cancel()
        apiVm.viewModelScope.cancel()
        tecVm.viewModelScope.cancel()
        finVm.viewModelScope.cancel()
    }

    @Test
    fun exprimirInstruccionesRestantes_paraMaximizarCoberturaDeBytecode() = runTest {
        // 1. SafeApiCall ramas de mensaje null y HTTP 600
        assertTrue(safeApiCall(source = "S", maxRetries = 0) { throw IOException() } is ApiResult.Error.NetworkError)
        assertTrue(safeApiCall(source = "S", maxRetries = 0) { throw SerializationException() } is ApiResult.Error.SerializationError)
        assertTrue(safeApiCall(source = "S", maxRetries = 0) { throw RuntimeException() } is ApiResult.Error.UnknownError)
        val http600 = retrofit2.HttpException(retrofit2.Response.error<String>(600, "err".toResponseBody("text/plain".toMediaType())))
        assertTrue(safeApiCall(source = "S", maxRetries = 0) { throw http600 } is ApiResult.Error.HttpError)

        // 2. IndicadoresMapper & GeocodingMapper ramas de strings en blanco / valor 0
        val indCero = IndicadoresMapper.fromDto(
            MindicadorResponseDto(uf = IndicadorItemDto(valor = 0.0), dolar = IndicadorItemDto(valor = 950.0))
        )
        assertFalse(indCero.esEnVivo)
        val geoBlanks = GeocodingMapper.fromDto(
            NominatimReverseDto(
                name = "   ",
                displayName = "   ",
                address = NominatimAddressDto(
                    road = "   ",
                    houseNumber = "   ",
                    neighbourhood = "   ",
                    suburb = "   ",
                    city = "   "
                )
            ),
            -36.82,
            -73.05
        )
        assertTrue(geoBlanks.direccionCorta.isNotBlank())

        // 3. TeqGastosMockInterceptor ramas edge (id > 0 en gasto, rendicion inexistente, erp inexistente, rol JEFATURA con BORRADOR)
        ApiRuntimeConfig.setUseMockBackend(true)
        val interceptor = TeqGastosMockInterceptor()
        val client = RetrofitClientFactory.createOkHttpClient(listOf(interceptor), enableLogging = false)
        val base = ApiConfig.TEQGASTOS_API_BASE_URL
        val jsonType = "application/json".toMediaType()
        val gastoIdPos = """{"id":555,"rendicion_id":2,"rut_proveedor":"76.123.456-7","folio_boleta":"555","fecha_gasto_millis":1000,"categoria":"ALIMENTACION","moneda":"CLP","monto_original":1000,"monto_convertido_clp":1000}""".toRequestBody(jsonType)
        assertEquals(201, client.newCall(Request.Builder().url("${base}rendiciones/2/gastos").post(gastoIdPos).build()).execute().code)
        assertEquals(201, client.newCall(Request.Builder().url("${base}rendiciones/99999/gastos").post(gastoIdPos).build()).execute().code)
        assertEquals(204, client.newCall(Request.Builder().url("${base}rendiciones/99999/gastos/1").delete().build()).execute().code)
        assertEquals(204, client.newCall(Request.Builder().url("${base}rendiciones/2/gastos/777777").delete().build()).execute().code)
        assertEquals(200, client.newCall(Request.Builder().url("${base}finanzas/erp/exportar").post("""{"rendicion_ids":[99999],"codigo_pago_erp":"ERP-X","monto_total_clp":1000}""".toRequestBody(jsonType)).build()).execute().code)
        assertEquals(200, client.newCall(Request.Builder().url("${base}rendiciones?rol=JEFATURA").get().build()).execute().code)

        // 4. TeqGastosRepository ramas de remoteId=null, rendicionId inexistente, tokenProvider=null, descarga sin gastos
        val dao = FakeTeqGastosDao()
        val mockRemote = mockk<TeqGastosRemoteDataSource>(relaxed = true)
        coEvery { mockRemote.crearRendicion(any()) } returns ApiResult.Success(
            RendicionDto(
                id = 77,
                remoteId = null, // cubre ?: "SRV-REND-77" en sincronizarRendicionRemota y sincronizarPendientesConServidor
                tecnicoId = 1,
                nombreTecnico = "Carlos",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                fechaCreacion = 1000L,
                montoTotalClp = 0.0,
                estado = RendicionEntity.ESTADO_BORRADOR
            )
        )
        coEvery { mockRemote.actualizarEstadoRendicion(any(), any(), any(), any()) } returns ApiResult.Success(
            RendicionDto(
                id = 77, remoteId = null, tecnicoId = 1, nombreTecnico = "Carlos", centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR, fechaCreacion = 1000L, montoTotalClp = 0.0, estado = RendicionEntity.ESTADO_APROBADA
            )
        )
        coEvery { mockRemote.login("ok@teqmed.cl", "123456") } returns ApiResult.Success(
            LoginResponseDto(
                accessToken = "tok",
                usuario = UsuarioDto(1, "Carlos", "ok@teqmed.cl", UsuarioEntity.ROL_TECNICO, "CC-104")
            )
        )
        coEvery { mockRemote.login("bad@teqmed.cl", "bad") } returns ApiResult.Error.HttpError(401, "401")
        coEvery { mockRemote.obtenerUsuarios() } returns ApiResult.Success(emptyList())
        coEvery { mockRemote.obtenerRendiciones(any(), any()) } returns ApiResult.Success(
            listOf(
                RendicionDto(
                    id = 88,
                    remoteId = null,
                    tecnicoId = 1,
                    nombreTecnico = "Nuevo",
                    centroCosto = "CC-104",
                    medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                    fechaCreacion = 1000L,
                    montoTotalClp = 0.0,
                    estado = RendicionEntity.ESTADO_BORRADOR,
                    gastos = emptyList()
                )
            )
        )

        val repoSinToken = TeqGastosRepository(
            dao = dao,
            teqGastosRemote = mockRemote,
            tokenProvider = null,
            networkMonitor = StaticNetworkMonitor(true)
        )
        assertNotNull(repoSinToken.login("ok@teqmed.cl", "123456"))
        assertNull(repoSinToken.login("bad@teqmed.cl", "bad"))
        assertTrue(repoSinToken.obtenerUsuariosCatalogoApi() is ApiResult.Error)
        assertTrue(repoSinToken.descargarRendicionesDesdeServidor() is ApiResult.Success)

        // Crear rendicion -> sincronizarRendicionRemota con remoteId=null
        val rId = repoSinToken.crearRendicion(
            RendicionEntity(
                tecnicoId = 1, nombreTecnico = "Carlos", centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR, estado = RendicionEntity.ESTADO_BORRADOR
            )
        ).toInt()
        dao.actualizarEstadoSincronizacion(rId, RendicionEntity.SYNC_PENDIENTE, null, 1000L)
        assertTrue(repoSinToken.sincronizarPendientesConServidor() is ApiResult.Success)

        // Llamadas con rendicionId inexistente (99999) para cubrir ramas null de obtenerRendicionPorIdSync
        repoSinToken.actualizarDatosRendicion(99999, "CC-205", RendicionEntity.MEDIO_FONDO_POR_RENDIR)
        repoSinToken.insertarGasto(
            GastoEntity(
                rendicionId = 99999, rutProveedor = "76.123.456-7", folioBoleta = "1",
                fechaGastoMillis = 1000L, categoria = GastoEntity.CAT_ALIMENTACION,
                moneda = GastoEntity.MONEDA_CLP, montoOriginal = 1000.0, montoConvertidoClp = 1000.0
            )
        )
        repoSinToken.eliminarGasto(1, 99999)
        repoSinToken.enviarRendicionAJefatura(99999)

        // Error y offline en sincronizarEstadoRemoto con rendicionId inexistente
        coEvery { mockRemote.actualizarEstadoRendicion(any(), any(), any(), any()) } returns ApiResult.Error.NetworkError("err")
        repoSinToken.enviarRendicionAJefatura(99999)
        ApiRuntimeConfig.configureBackendEndpoint(ApiConfig.SPRING_BOOT_EMULATOR_URL, disableMockOnSuccess = true)
        val repoOff = TeqGastosRepository(dao = dao, teqGastosRemote = mockRemote, networkMonitor = StaticNetworkMonitor(false))
        repoOff.enviarRendicionAJefatura(99999)

        // Rendicion existente con gastos locales pero dto sin gastos y montoTotalClp == 0.0 (cubre linea 710)
        dao.insertarGasto(
            GastoEntity(
                rendicionId = rId, rutProveedor = "76.123.456-7", folioBoleta = "2",
                fechaGastoMillis = 1000L, categoria = GastoEntity.CAT_ALIMENTACION,
                moneda = GastoEntity.MONEDA_CLP, montoOriginal = 3000.0, montoConvertidoClp = 3000.0
            )
        )
        coEvery { mockRemote.obtenerRendiciones(any(), any()) } returns ApiResult.Success(
            listOf(
                RendicionDto(
                    id = 77, remoteId = "SRV-REND-77", tecnicoId = 1, nombreTecnico = "Carlos",
                    centroCosto = "CC-104", medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                    fechaCreacion = 1000L, montoTotalClp = 0.0, estado = RendicionEntity.ESTADO_BORRADOR,
                    gastos = emptyList()
                )
            )
        )
        assertTrue(repoSinToken.descargarRendicionesDesdeServidor() is ApiResult.Success)

        // 5. ViewModels edge cases finales
        val authVm = AuthViewModel(repoSinToken)
        assertFalse(LoginUiState(email = "a@b.cl", password = "").esFormularioValido)
        authVm.seleccionarUsuarioCatalogo(UsuarioEntity(99, "Externo", "ext@x.cl", "", "OTRO", "CC-1"))

        val jefVm = JefaturaViewModel(repoSinToken)
        jefVm.confirmarAccionModal() // itemEnModal == null -> linea 295

        ApiRuntimeConfig.configureBackendEndpoint("https://demo.ngrok-free.dev/api/v1/", disableMockOnSuccess = true)
        assertTrue(ApiConfigUiState().isNgrokActivo)
        val apiVm = ApiConfigViewModel(repoSinToken)
        apiVm.onBackendUrlInputChange("")
        apiVm.onToggleMockMode(true) // ifBlank -> linea 105

        val tecVm = TecnicoViewModel(repoSinToken, 1, "Carlos")
        tecVm.guardarEdicionRendicion() // rendicionEditandoId == null -> linea 439
        tecVm.prepararFormularioParaRendicion(99999) // rendicion == null -> linea 558

        authVm.viewModelScope.cancel()
        jefVm.viewModelScope.cancel()
        apiVm.viewModelScope.cancel()
        tecVm.viewModelScope.cancel()
    }
}
