package cl.duoc.teqgastos.ui.screens

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.teqgastos.data.local.entities.GastoEntity
import cl.duoc.teqgastos.data.local.entities.RendicionEntity
import cl.duoc.teqgastos.data.local.entities.UsuarioEntity
import cl.duoc.teqgastos.data.remote.api.TeqGastosApiService
import cl.duoc.teqgastos.data.remote.core.ApiConfig
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeConfig
import cl.duoc.teqgastos.data.remote.core.RetrofitClientFactory
import cl.duoc.teqgastos.data.remote.core.StaticNetworkMonitor
import cl.duoc.teqgastos.data.remote.core.getOrNull
import cl.duoc.teqgastos.data.remote.core.map
import cl.duoc.teqgastos.data.remote.core.onError
import cl.duoc.teqgastos.data.remote.core.onSuccess
import cl.duoc.teqgastos.data.remote.datasource.TeqGastosRemoteDataSource
import cl.duoc.teqgastos.data.remote.dto.ActualizarRendicionRequestDto
import cl.duoc.teqgastos.data.remote.dto.GastoDto
import cl.duoc.teqgastos.data.remote.dto.OpcionCatalogoDto
import cl.duoc.teqgastos.data.remote.dto.RendicionDto
import cl.duoc.teqgastos.data.remote.mock.TeqGastosMockInterceptor
import cl.duoc.teqgastos.data.repository.FakeTeqGastosDao
import cl.duoc.teqgastos.data.repository.TeqGastosRepository
import cl.duoc.teqgastos.domain.model.ApiSyncSummary
import cl.duoc.teqgastos.domain.model.SyncEstado
import cl.duoc.teqgastos.domain.model.TasasCambio
import cl.duoc.teqgastos.domain.model.UbicacionResuelta
import cl.duoc.teqgastos.ui.screens.api.ApiConfigViewModel
import cl.duoc.teqgastos.ui.screens.api.ApiConfigViewModelFactory
import cl.duoc.teqgastos.ui.screens.auth.AuthViewModel
import cl.duoc.teqgastos.ui.screens.auth.AuthViewModelFactory
import cl.duoc.teqgastos.ui.screens.auth.PerfilDemo
import cl.duoc.teqgastos.ui.screens.finanzas.FinanzasViewModel
import cl.duoc.teqgastos.ui.screens.finanzas.FinanzasViewModelFactory
import cl.duoc.teqgastos.ui.screens.jefatura.AccionRevisionJefatura
import cl.duoc.teqgastos.ui.screens.jefatura.JefaturaViewModel
import cl.duoc.teqgastos.ui.screens.jefatura.JefaturaViewModelFactory
import cl.duoc.teqgastos.ui.screens.tecnico.CategoriaGastoUi
import cl.duoc.teqgastos.ui.screens.tecnico.TecnicoViewModel
import cl.duoc.teqgastos.ui.screens.tecnico.TecnicoViewModelFactory
import cl.duoc.teqgastos.utils.CsvExporter
import cl.duoc.teqgastos.utils.MainDispatcherRule
import cl.duoc.teqgastos.utils.ResultadoExportacionCsv
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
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
 * Suite integral de pruebas de lógica de aplicación y negocio
 * con **JUnit 4 + MockK**, verificando ViewModels, Repositorio, Mock REST CRUD, Modelos y Factories.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsCoverageAndMockKTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class DummyViewModel : ViewModel()

    @Before
    fun setUp() {
        ApiRuntimeConfig.resetDefaults()
    }

    @After
    fun tearDown() {
        unmockkAll()
        ApiRuntimeConfig.resetDefaults()
    }

    @Test
    fun domainModelsYApiResultExtensions_operanCorrectamente() {
        val summary = ApiSyncSummary(
            totalPendientes = 2,
            totalSincronizadas = 5,
            ultimaSincronizacionMillis = 1_700_000_000_000L,
            isOnline = true,
            useMockBackend = false,
            backendBaseUrl = ApiConfig.SPRING_BOOT_EMULATOR_URL
        )
        assertEquals(2, summary.totalPendientes)
        assertEquals(5, summary.totalSincronizadas)
        assertEquals(SyncEstado.SINCRONIZADO, SyncEstado.fromCodigo("sincronizado"))
        assertEquals(SyncEstado.ERROR_SYNC, SyncEstado.fromCodigo("ERROR_SYNC"))
        assertEquals(SyncEstado.PENDIENTE_SYNC, SyncEstado.fromCodigo(null))

        val tasas = TasasCambio.DEFAULT_OFFLINE.copy(valorUfClp = 40000.0)
        assertEquals(40000.0, tasas.valorUfClp, 0.01)

        val ubicacion = UbicacionResuelta.fallback(-36.8270, -73.0503)
        assertTrue(ubicacion.direccionCorta.isNotBlank())

        var capturadoExito = 0
        var capturadoError: String? = null

        val ok: ApiResult<Int> = ApiResult.Success(10, fromCache = false, source = "SpringBoot")
        val mapeado = ok.map { it * 2 }
        mapeado.onSuccess { capturadoExito = it.data }.onError { capturadoError = it.message }
        assertEquals(20, mapeado.getOrNull())
        assertEquals(20, capturadoExito)
        assertNull(capturadoError)

        val err: ApiResult<Int> = ApiResult.Error.HttpError(500, "Error interno", "{}")
        val errMapeado = err.map { it * 2 }
        errMapeado.onSuccess { capturadoExito = 99 }.onError { capturadoError = it.message }
        assertNull(errMapeado.getOrNull())
        assertEquals("Error interno", capturadoError)
    }

    @Test
    fun viewModelFactories_creanInstanciasYLanzanExcepcionAnteClaseDesconocida() {
        val repo = TeqGastosRepository(FakeTeqGastosDao())

        assertNotNull(TecnicoViewModelFactory(repo, 1, "Carlos Muñoz").create(TecnicoViewModel::class.java))
        assertNotNull(JefaturaViewModelFactory(repo).create(JefaturaViewModel::class.java))
        assertNotNull(FinanzasViewModelFactory(repo).create(FinanzasViewModel::class.java))
        assertNotNull(AuthViewModelFactory(repo).create(AuthViewModel::class.java))
        assertNotNull(ApiConfigViewModelFactory(repo).create(ApiConfigViewModel::class.java))

        var fallosEsperados = 0
        listOf(
            { TecnicoViewModelFactory(repo, 1, "Carlos").create(DummyViewModel::class.java) },
            { JefaturaViewModelFactory(repo).create(DummyViewModel::class.java) },
            { FinanzasViewModelFactory(repo).create(DummyViewModel::class.java) },
            { AuthViewModelFactory(repo).create(DummyViewModel::class.java) },
            { ApiConfigViewModelFactory(repo).create(DummyViewModel::class.java) }
        ).forEach { bloque ->
            try {
                bloque()
            } catch (_: IllegalArgumentException) {
                fallosEsperados++
            }
        }
        assertEquals(5, fallosEsperados)
    }

    @Test
    fun tecnicoViewModel_cubreFlujosDeConfiguracionFiltrosMonedasGpsYAcciones() = runTest {
        val fakeDao = FakeTeqGastosDao()
        val mockRemote = mockk<TeqGastosRemoteDataSource>(relaxed = true)
        coEvery { mockRemote.obtenerRendiciones(any(), any()) } returns ApiResult.Success(emptyList())
        coEvery { mockRemote.crearRendicion(any()) } returns ApiResult.Error.NetworkError("Sin servidor")
        coEvery { mockRemote.registrarGasto(any(), any()) } returns ApiResult.Error.NetworkError("Sin servidor")

        val repo = TeqGastosRepository(
            dao = fakeDao,
            teqGastosRemote = mockRemote,
            networkMonitor = StaticNetworkMonitor(true)
        )
        val vm = TecnicoViewModel(repo, tecnicoId = 1, nombreTecnico = "Carlos Muñoz")
        val subRendiciones = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.misRendiciones.collect {}
        }
        val subGastos = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.gastosPorRendicion.collect {}
        }

        vm.configurarTecnicoActivo(
            tecnicoId = 9,
            nombreTecnico = "Pedro Ramírez",
            email = "pedro@teqmed.cl",
            centroCostoAutorizado = "CC-208 · Soporte Biomédico Sur"
        )
        assertEquals("PR", vm.uiState.value.inicialesTecnico)
        assertEquals("CC-208 · Soporte Biomédico Sur", vm.uiState.value.centroCostoActivo)

        vm.alternarFiltroEditables()
        assertTrue(vm.uiState.value.mostrarSoloEditables)
        vm.alternarCentroCosto()
        vm.onSearchQueryChange("Hospital")
        assertEquals("Hospital", vm.uiState.value.searchQuery)
        vm.onTabSelected("Reportes")
        assertEquals("Reportes", vm.uiState.value.tabActiva)

        vm.abrirDialogoNuevaRendicion()
        vm.onNuevoCentroCostoChange("")
        vm.crearNuevaRendicion()
        assertNotNull(vm.uiState.value.nuevoCentroCostoError)
        vm.cerrarDialogoNuevaRendicion()

        vm.abrirDialogoNuevaRendicion()
        vm.onNuevoCentroCostoChange("CC-104 · Operaciones Concepción")
        var carpetaId = 0
        vm.crearNuevaRendicion { carpetaId = it }
        assertTrue(carpetaId > 0)

        val carpetaCreada = repo.obtenerRendicionPorId(carpetaId).first()!!
        vm.abrirDialogoEditarRendicion(carpetaCreada)
        vm.onNuevoCentroCostoChange("X")
        vm.guardarEdicionRendicion()
        assertNotNull(vm.uiState.value.nuevoCentroCostoError)
        vm.cerrarDialogoNuevaRendicion()

        vm.prepararFormularioParaRendicion(carpetaId)
        vm.onRutChange("76.123.456-7")
        vm.onFolioChange("554433")
        vm.onMontoChange("10")
        vm.onMonedaChange(GastoEntity.MONEDA_USD)
        assertEquals(GastoEntity.MONEDA_USD, vm.uiState.value.moneda)
        vm.onCategoriaChange(CategoriaGastoUi.COMBUSTIBLE)
        assertEquals(CategoriaGastoUi.COMBUSTIBLE, vm.uiState.value.categoriaSeleccionada)
        vm.onFechaChange(System.currentTimeMillis() - 60_000L)
        vm.onFotoCapturada("content://boletas/foto1.jpg")
        vm.onToggleFotoComprobante()
        assertNull(vm.uiState.value.fotoUri)
        vm.onToggleFotoComprobante()
        assertNotNull(vm.uiState.value.fotoUri)
        vm.onActualizarUbicacion(-36.8201, -73.0444)
        assertTrue(vm.uiState.value.ubicacionCapturada)

        var guardadoOk = false
        vm.enviarRendicion { guardadoOk = true }
        assertTrue(guardadoOk)

        val gastos = repo.obtenerGastosPorRendicion(carpetaId).first()
        assertEquals(1, gastos.size)
        vm.eliminarGastoDeRendicion(gastos.first().id, carpetaId)
        assertEquals(0, repo.obtenerGastosPorRendicion(carpetaId).first().size)

        vm.enviarRendicionAJefatura(carpetaId)
        assertEquals(RendicionEntity.ESTADO_PENDIENTE_JEFATURA, repo.obtenerRendicionPorId(carpetaId).first()?.estado)

        vm.sincronizarConServidor()
        vm.limpiarMensajesFeedback()
        assertNull(vm.uiState.value.mensajeExito)

        subRendiciones.cancel()
        subGastos.cancel()
    }

    @Test
    fun finanzasYJefaturaYApiConfigViewModels_cubrenExportacionCsvConMockKFiltrosYSyncError() = runTest {
        ApiRuntimeConfig.configureBackendEndpoint(ApiConfig.SPRING_BOOT_EMULATOR_URL, disableMockOnSuccess = true)

        val fakeDao = FakeTeqGastosDao()
        val mockRemote = mockk<TeqGastosRemoteDataSource>(relaxed = true)
        coEvery { mockRemote.crearRendicion(any()) } returns ApiResult.Error.NetworkError("Timeout")
        coEvery { mockRemote.actualizarEstadoRendicion(any(), any(), any(), any()) } returns ApiResult.Error.NetworkError("Timeout")
        coEvery { mockRemote.obtenerRendiciones(any(), any()) } returns ApiResult.Error.NetworkError("Timeout")
        coEvery { mockRemote.exportarLoteErp(any()) } returns ApiResult.Error.HttpError(503, "ERP ocupado")
        coEvery { mockRemote.checkHealth() } returns ApiResult.Error.NetworkError("Servidor apagado")

        val repo = TeqGastosRepository(
            dao = fakeDao,
            teqGastosRemote = mockRemote,
            networkMonitor = StaticNetworkMonitor(true)
        )

        val idRend = fakeDao.insertarRendicion(
            RendicionEntity(
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                montoTotalClp = 12500.0,
                estado = RendicionEntity.ESTADO_APROBADA,
                syncStatus = RendicionEntity.SYNC_PENDIENTE
            )
        ).toInt()
        fakeDao.insertarGasto(
            GastoEntity(
                rendicionId = idRend,
                rutProveedor = "76.543.210-K",
                folioBoleta = "991122",
                fechaGastoMillis = System.currentTimeMillis(),
                categoria = GastoEntity.CAT_ALIMENTACION,
                moneda = GastoEntity.MONEDA_CLP,
                montoOriginal = 12500.0,
                montoConvertidoClp = 12500.0,
                fotoUri = "content://boletas/1.jpg",
                latitud = -36.82,
                longitud = -73.05
            )
        )

        val jefaturaVm = JefaturaViewModel(repo)
        val subJef = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            jefaturaVm.itemsEvaluacion.collect {}
        }
        jefaturaVm.onSearchQueryChange("Carlos")
        jefaturaVm.alternarFiltroPendientes()
        jefaturaVm.onTabSelected("Rendiciones")
        jefaturaVm.onTabSelected("Inicio")
        jefaturaVm.alternarExpansionRendicion(idRend)
        assertEquals(idRend, jefaturaVm.uiState.value.rendicionExpandidaId)
        jefaturaVm.alternarExpansionRendicion(idRend)
        assertNull(jefaturaVm.uiState.value.rendicionExpandidaId)
        val itemJef = jefaturaVm.itemsEvaluacion.value.first()
        jefaturaVm.inspeccionarGasto(itemJef.gastosAuditados.firstOrNull())
        jefaturaVm.abrirModalRevision(itemJef, AccionRevisionJefatura.OBSERVAR)
        jefaturaVm.cerrarModalRevision()
        jefaturaVm.sincronizarConServidor()
        assertNotNull(jefaturaVm.uiState.value.mensajeFeedback)

        // MockK sobre CsvExporter para aislar FileProvider Android en JVM puro
        mockkObject(CsvExporter)
        val mockContext = mockk<Context>(relaxed = true)
        val mockUri = mockk<Uri>(relaxed = true)
        every {
            CsvExporter.generarArchivoCsvErp(any(), any(), "PAG-2026-9901")
        } returns ResultadoExportacionCsv(
            archivo = File("teqgastos_erp_PAG-2026-9901.csv"),
            uri = mockUri,
            nombreArchivo = "teqgastos_erp_PAG-2026-9901.csv",
            rutaAbsoluta = "/cache/boletas/teqgastos_erp_PAG-2026-9901.csv",
            contenidoCsv = "RendicionID,CodigoPagoERP\n$idRend,PAG-2026-9901",
            cantidadRegistros = 1,
            montoTotalExportadoClp = 12500.0
        )

        val finanzasVm = FinanzasViewModel(repo)
        val subFin = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            finanzasVm.itemsFinanzas.collect {}
        }
        finanzasVm.onSearchQueryChange("CC-104")
        finanzasVm.alternarFiltroPagadas()
        finanzasVm.onTabSelected("Rendiciones")
        finanzasVm.onTabSelected("Inicio")
        finanzasVm.sincronizarConServidor()

        finanzasVm.onCodigoPagoChange("")
        finanzasVm.exportarErpCsv(mockContext)
        assertNotNull(finanzasVm.uiState.value.codigoPagoError)

        finanzasVm.onCodigoPagoChange("PAG-2026-9901")
        finanzasVm.exportarErpCsv(mockContext)
        assertNotNull(finanzasVm.uiState.value.resultadoCsvDialog)
        assertTrue(finanzasVm.uiState.value.csvGenerado?.contains("PAG-2026-9901") == true)
        finanzasVm.cerrarDialogoCsv()
        assertNull(finanzasVm.uiState.value.resultadoCsvDialog)

        val apiVm = ApiConfigViewModel(repo)
        apiVm.onBackendUrlInputChange("url-invalida")
        apiVm.aplicarUrlNgrokYProbar()
        assertNotNull(apiVm.uiState.value.backendUrlError)
        apiVm.onBackendUrlInputChange("http://a")
        apiVm.aplicarUrlNgrokYProbar()
        assertNotNull(apiVm.uiState.value.backendUrlError)
        apiVm.probarConexionApi()
        assertEquals(false, apiVm.uiState.value.healthStatusOk)
        apiVm.sincronizarTodoConServidor()
        apiVm.onToggleMockMode(true)
        assertTrue(apiVm.uiState.value.useMockBackend)

        fakeDao.insertarUsuarios(
            listOf(
                UsuarioEntity(1, "Carlos Muñoz", "tecnico@teqmed.cl", "123456", UsuarioEntity.ROL_TECNICO, "CC-104")
            )
        )
        val authVm = AuthViewModel(repo)
        authVm.seleccionarCredencialesDemo(PerfilDemo.TECNICO, autoIniciarSesion = true)
        assertNotNull(authVm.uiState.value.usuarioAutenticado)

        subJef.cancel()
        subFin.cancel()
    }

    @Test
    fun repositoryYMockInterceptor_cubrenCrudCompletoConsultasPorRolYFusionRemota() = runTest {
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

        // Probar PUT y DELETE directamente contra TeqGastosMockInterceptor
        val editadaMock = api.actualizarRendicion(
            rendicionId = 1001,
            request = ActualizarRendicionRequestDto(
                centroCosto = "CC-305 · Urgencia",
                medioPago = RendicionEntity.MEDIO_TARJETA_CORPORATIVA
            )
        )
        assertEquals("CC-305 · Urgencia", editadaMock.centroCosto)

        val responseDelete = api.eliminarRendicion(1001)
        assertTrue(responseDelete.isSuccessful)

        val fakeDao = FakeTeqGastosDao()
        val mockRemote = mockk<TeqGastosRemoteDataSource>()
        coEvery { mockRemote.obtenerRendiciones(any(), any()) } returns ApiResult.Success(
            listOf(
                RendicionDto(
                    id = 401,
                    remoteId = "SRV-REND-401",
                    tecnicoId = 1,
                    nombreTecnico = "Carlos Muñoz",
                    centroCosto = "CC-104",
                    medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                    fechaCreacion = 1_700_000_000_000L,
                    montoTotalClp = 9500.0,
                    estado = RendicionEntity.ESTADO_APROBADA,
                    gastos = listOf(
                        GastoDto(
                            id = 1,
                            rendicionId = 401,
                            rutProveedor = "76.111.222-3",
                            folioBoleta = "778899",
                            fechaGastoMillis = 1_700_000_000_000L,
                            categoria = GastoEntity.CAT_ALIMENTACION,
                            moneda = GastoEntity.MONEDA_CLP,
                            montoOriginal = 9500.0,
                            montoConvertidoClp = 9500.0
                        )
                    )
                )
            )
        )
        coEvery { mockRemote.actualizarEstadoRendicion(any(), any(), any(), any()) } returns ApiResult.Success(
            RendicionDto(
                id = 401,
                remoteId = "SRV-REND-401",
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                fechaCreacion = 1_700_000_000_000L,
                estado = RendicionEntity.ESTADO_PAGADA_ERP,
                codigoPagoFinanzas = "PAG-401"
            )
        )

        val repo = TeqGastosRepository(
            dao = fakeDao,
            teqGastosRemote = mockRemote,
            networkMonitor = StaticNetworkMonitor(true)
        )

        val r1 = repo.descargarRendicionesDesdeServidor()
        val r2 = repo.descargarRendicionesDesdeServidor()
        assertTrue(r1 is ApiResult.Success)
        assertTrue(r2 is ApiResult.Success)

        val uTec = UsuarioEntity(1, "Carlos", "t@teqmed.cl", "123456", UsuarioEntity.ROL_TECNICO, "CC-104")
        val uJef = UsuarioEntity(2, "Andrea", "j@teqmed.cl", "123456", UsuarioEntity.ROL_JEFATURA, "CC-104")
        val uFin = UsuarioEntity(3, "Roberto", "f@teqmed.cl", "123456", UsuarioEntity.ROL_FINANZAS, "CC-104")
        val uOtro = UsuarioEntity(4, "Admin", "a@teqmed.cl", "123456", "ADMIN", "CC-104")

        assertEquals(1, repo.obtenerRendicionesPorRol(uTec).first().size)
        assertEquals(1, repo.obtenerRendicionesPorRol(uJef).first().size)
        assertEquals(1, repo.obtenerRendicionesPorRol(uFin).first().size)
        assertEquals(1, repo.obtenerRendicionesPorRol(uOtro).first().size)
        assertEquals(1, repo.obtenerRendicionesPorTecnico(1).first().size)
        assertEquals(1, repo.obtenerRendicionesPorEstado(RendicionEntity.ESTADO_APROBADA).first().size)

        repo.registrarPagoFinanzas(401, "PAG-401")
        assertEquals(RendicionEntity.ESTADO_PAGADA_ERP, repo.obtenerRendicionPorId(401).first()?.estado)
    }

    @Test
    fun catalogosComboBoxEndToEnd_pueblanTodosLosViewModelsYValidanTopesDinamicosDeLaApi() = runTest {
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
        val remote = TeqGastosRemoteDataSource(api)

        // Agregar una nueva categoría y un nuevo centro de costo en la API antes de cargar los Combo Boxes
        val nuevaCat = remote.crearOpcionCatalogo(
            OpcionCatalogoDto(
                tipo = "CATEGORIA_GASTO",
                codigo = "TRANSPORTE_AEREO",
                etiqueta = "Pasaje Aéreo Clínico",
                topeMaximoClp = 120_000.0,
                subtitulo = "$120.000/vuelo",
                orden = 6
            )
        )
        assertTrue(nuevaCat is ApiResult.Success)

        val repo = TeqGastosRepository(
            dao = FakeTeqGastosDao(),
            teqGastosRemote = remote,
            networkMonitor = StaticNetworkMonitor(true)
        )

        val authVm = AuthViewModel(repo)
        val authState = withContext(Dispatchers.Default) {
            withTimeout(5_000L) {
                authVm.uiState.first { it.usuariosCargadosDesdeApi && it.usuariosCatalogoApi.size == 3 }
            }
        }
        assertEquals(3, authState.usuariosCatalogoApi.size)
        authVm.seleccionarUsuarioCatalogo(authState.usuariosCatalogoApi[1])
        assertEquals("jefatura@teqmed.cl", authVm.uiState.value.email)

        val tecnicoVm = TecnicoViewModel(repo, tecnicoId = 1, nombreTecnico = "Carlos Muñoz")
        withContext(Dispatchers.Default) {
            withTimeout(5_000L) {
                tecnicoVm.uiState.first { it.catalogos.cargadoDesdeApi }
            }
        }
        assertTrue(tecnicoVm.centrosCostoDisponibles.any { it.contains("CC-310") })

        tecnicoVm.onCentroCostoActivoChange("CC-310 · Clínica Biobío Urgencias")
        assertEquals("CC-310 · Clínica Biobío Urgencias", tecnicoVm.uiState.value.centroCostoActivo)

        tecnicoVm.onCategoriaCodigoChange("TRANSPORTE_AEREO")
        assertEquals(120_000.0, tecnicoVm.uiState.value.topeCategoriaActivaClp, 0.01)

        tecnicoVm.onMontoChange("100000")
        assertNull("100.000 CLP debe ser válido para tope API de 120.000 CLP", tecnicoVm.uiState.value.montoError)

        tecnicoVm.onMontoChange("135000")
        assertNotNull("135.000 CLP debe exceder tope API de 120.000 CLP", tecnicoVm.uiState.value.montoError)

        val jefaturaVm = JefaturaViewModel(repo)
        val primerMotivo = jefaturaVm.uiState.value.motivosRevisionCatalogo.first()
        jefaturaVm.onMotivoCatalogoSeleccionado(primerMotivo)
        assertEquals(primerMotivo.etiqueta, jefaturaVm.uiState.value.comentarioModal)

        val finanzasVm = FinanzasViewModel(repo)
        finanzasVm.onCategoriaFiltroChange("TRANSPORTE_AEREO")
        assertEquals("TRANSPORTE_AEREO", finanzasVm.uiState.value.categoriaFiltroCodigo)

        authVm.viewModelScope.cancel()
        tecnicoVm.viewModelScope.cancel()
        jefaturaVm.viewModelScope.cancel()
        finanzasVm.viewModelScope.cancel()
    }
}
