package cl.duoc.teqgastos.data.repository

import cl.duoc.teqgastos.data.local.dao.TeqGastosDao
import cl.duoc.teqgastos.data.local.entities.RendicionEntity
import cl.duoc.teqgastos.data.remote.core.ApiConfig
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeConfig
import cl.duoc.teqgastos.data.remote.core.SessionTokenProvider
import cl.duoc.teqgastos.data.remote.core.StaticNetworkMonitor
import cl.duoc.teqgastos.data.remote.datasource.GeocodingRemoteDataSource
import cl.duoc.teqgastos.data.remote.datasource.IndicadoresRemoteDataSource
import cl.duoc.teqgastos.data.remote.datasource.TeqGastosRemoteDataSource
import cl.duoc.teqgastos.data.remote.dto.ApiHealthDto
import cl.duoc.teqgastos.data.remote.dto.LoginResponseDto
import cl.duoc.teqgastos.data.remote.dto.RendicionDto
import cl.duoc.teqgastos.data.remote.dto.UsuarioDto
import cl.duoc.teqgastos.domain.model.TasasCambio
import cl.duoc.teqgastos.ui.screens.api.ApiConfigViewModel
import cl.duoc.teqgastos.ui.screens.tecnico.TecnicoViewModel
import cl.duoc.teqgastos.utils.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Suite de pruebas unitarias con **JUnit 4 + MockK** (`IE 3.2.1` - Evaluación Parcial 4 y 5).
 * Verifica aislamiento de dependencias con mocks (`coEvery`, `coVerify`) tanto en [TeqGastosRepository]
 * como en [TecnicoViewModel] y [ApiConfigViewModel], incluyendo operaciones CRUD completas (`POST`, `PUT`, `DELETE`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TeqGastosCrudAndMockKTest {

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
    fun repositoryCrudConMockK_actualizaYEliminaRendicionEnRoomYMicroservicioSpringBoot() = runTest {
        ApiRuntimeConfig.configureBackendEndpoint(ApiConfig.SPRING_BOOT_EMULATOR_URL, disableMockOnSuccess = true)

        val mockDao = mockk<TeqGastosDao>(relaxed = true)
        val mockRemote = mockk<TeqGastosRemoteDataSource>()
        val mockToken = mockk<SessionTokenProvider>(relaxed = true)
        every { mockToken.hasActiveToken } returns MutableStateFlow(true)
        every { mockDao.obtenerIndicadoresCache() } returns flowOf(null)

        val rendicionExistente = RendicionEntity(
            id = 7,
            tecnicoId = 1,
            nombreTecnico = "Carlos Muñoz",
            centroCosto = "CC-104",
            medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
            estado = RendicionEntity.ESTADO_BORRADOR,
            syncStatus = RendicionEntity.SYNC_SINCRONIZADO,
            remoteId = "SRV-REND-77"
        )
        coEvery { mockDao.obtenerRendicionPorIdSync(7) } returns rendicionExistente
        coEvery { mockDao.actualizarRendicion(any()) } just runs
        coEvery { mockDao.actualizarEstadoSincronizacion(any(), any(), any(), any()) } just runs
        coEvery { mockDao.eliminarRendicion(7) } just runs

        coEvery {
            mockRemote.actualizarRendicion(
                rendicionId = 77,
                centroCosto = "CC-208 · Soporte Biomédico",
                medioPago = RendicionEntity.MEDIO_TARJETA_CORPORATIVA,
                estado = RendicionEntity.ESTADO_BORRADOR,
                comentarioRevision = null
            )
        } returns ApiResult.Success(
            RendicionDto(
                id = 77,
                remoteId = "SRV-REND-77",
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-208 · Soporte Biomédico",
                medioPago = RendicionEntity.MEDIO_TARJETA_CORPORATIVA,
                fechaCreacion = 1_700_000_000_000L,
                montoTotalClp = 0.0,
                estado = RendicionEntity.ESTADO_BORRADOR
            )
        )
        coEvery { mockRemote.eliminarRendicion(77) } returns ApiResult.Success(Unit)

        val repository = TeqGastosRepository(
            dao = mockDao,
            teqGastosRemote = mockRemote,
            tokenProvider = mockToken,
            networkMonitor = StaticNetworkMonitor(true)
        )

        // 1. UPDATE (PUT /rendiciones/77)
        repository.actualizarDatosRendicion(
            rendicionId = 7,
            nuevoCentroCosto = "CC-208 · Soporte Biomédico",
            nuevoMedioPago = RendicionEntity.MEDIO_TARJETA_CORPORATIVA
        )
        coVerify(exactly = 1) {
            mockRemote.actualizarRendicion(
                rendicionId = 77,
                centroCosto = "CC-208 · Soporte Biomédico",
                medioPago = RendicionEntity.MEDIO_TARJETA_CORPORATIVA,
                estado = RendicionEntity.ESTADO_BORRADOR,
                comentarioRevision = null
            )
        }

        // 2. DELETE (DELETE /rendiciones/77)
        repository.eliminarRendicionCompleta(7)
        coVerify(exactly = 1) { mockDao.eliminarRendicion(7) }
        coVerify(exactly = 1) { mockRemote.eliminarRendicion(77) }
    }

    @Test
    fun repositoryLoginYApiExternaConMockK_almacenaJwtYCacheaMindicador() = runTest {
        ApiRuntimeConfig.configureBackendEndpoint(ApiConfig.SPRING_BOOT_EMULATOR_URL, disableMockOnSuccess = true)

        val mockDao = mockk<TeqGastosDao>(relaxed = true)
        val mockAuthRemote = mockk<TeqGastosRemoteDataSource>()
        val mockIndicadores = mockk<IndicadoresRemoteDataSource>()
        val mockGeocoding = mockk<GeocodingRemoteDataSource>()
        val mockToken = mockk<SessionTokenProvider>(relaxed = true)

        every { mockToken.hasActiveToken } returns MutableStateFlow(false)
        every { mockDao.obtenerIndicadoresCache() } returns flowOf(null)
        coEvery { mockDao.obtenerIndicadoresCacheSync() } returns null
        coEvery { mockDao.obtenerUsuarioPorId(1) } returns null

        coEvery { mockAuthRemote.login("tecnico@teqmed.cl", "123456") } returns ApiResult.Success(
            LoginResponseDto(
                accessToken = "jwt_mockk_springboot_token",
                usuario = UsuarioDto(1, "Carlos Muñoz", "tecnico@teqmed.cl", "TECNICO", "CC-104")
            )
        )
        coEvery { mockIndicadores.obtenerTasasCambioEnVivo() } returns ApiResult.Success(
            TasasCambio(
                valorUfClp = 41433.0,
                valorUsdClp = 1037.91,
                fechaIndicadores = "2026-11-29",
                actualizadoEnMillis = 1_764_000_000_000L,
                fuente = "API mindicador.cl",
                esEnVivo = true
            )
        )

        val repository = TeqGastosRepository(
            dao = mockDao,
            indicadoresRemote = mockIndicadores,
            geocodingRemote = mockGeocoding,
            teqGastosRemote = mockAuthRemote,
            tokenProvider = mockToken,
            networkMonitor = StaticNetworkMonitor(true)
        )

        val user = repository.login("tecnico@teqmed.cl", "123456")
        assertNotNull(user)
        coVerify(exactly = 1) { mockToken.saveAccessToken("jwt_mockk_springboot_token") }
        coVerify(exactly = 1) { mockDao.insertarUsuarios(any()) }

        val tasas = repository.sincronizarIndicadoresEconomicos(forzar = true)
        assertTrue(tasas is ApiResult.Success)
        coVerify(exactly = 1) { mockDao.guardarIndicadoresCache(any()) }
    }

    @Test
    fun tecnicoViewModelCrudYApiConfigSpringBoot_actualizanYEliminanCarpeta() = runTest {
        val fakeDao = FakeTeqGastosDao()
        val mockRemote = mockk<TeqGastosRemoteDataSource>(relaxed = true)
        coEvery { mockRemote.checkHealth() } returns ApiResult.Success(
            ApiHealthDto(status = "UP", service = "TeqGastos Spring Boot Gateway", mode = "SPRING_BOOT_MICROSERVICES")
        )
        coEvery { mockRemote.crearRendicion(any()) } returns ApiResult.Success(
            RendicionDto(
                id = 101,
                remoteId = "SRV-REND-101",
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                fechaCreacion = 1_700_000_000_000L,
                estado = RendicionEntity.ESTADO_BORRADOR
            )
        )
        coEvery { mockRemote.actualizarRendicion(any(), any(), any(), any(), any()) } returns ApiResult.Success(
            RendicionDto(
                id = 101,
                remoteId = "SRV-REND-101",
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-208 · Soporte Biomédico Sur",
                medioPago = RendicionEntity.MEDIO_DINERO_PROPIO,
                fechaCreacion = 1_700_000_000_000L,
                estado = RendicionEntity.ESTADO_BORRADOR
            )
        )
        coEvery { mockRemote.eliminarRendicion(any()) } returns ApiResult.Success(Unit)

        val repo = TeqGastosRepository(
            dao = fakeDao,
            teqGastosRemote = mockRemote,
            networkMonitor = StaticNetworkMonitor(true)
        )
        val apiVm = ApiConfigViewModel(repo)
        apiVm.conectarSpringBootLocal()
        assertFalse(apiVm.uiState.value.useMockBackend)
        assertEquals(ApiConfig.SPRING_BOOT_EMULATOR_URL, apiVm.uiState.value.backendUrlActiva)
        assertEquals(true, apiVm.uiState.value.healthStatusOk)

        val tecnicoVm = TecnicoViewModel(repo, tecnicoId = 1, nombreTecnico = "Carlos Muñoz")
        var idCreada = 0
        tecnicoVm.abrirDialogoNuevaRendicion()
        tecnicoVm.crearNuevaRendicion { idCreada = it }
        assertTrue(idCreada > 0)

        val creadaEnRoom = repo.obtenerRendicionPorId(idCreada).first()!!
        tecnicoVm.abrirDialogoEditarRendicion(creadaEnRoom)
        tecnicoVm.onNuevoCentroCostoChange("CC-208 · Soporte Biomédico Sur")
        tecnicoVm.onNuevoMedioPagoChange(RendicionEntity.MEDIO_DINERO_PROPIO)
        tecnicoVm.guardarEdicionRendicion()

        val editadaEnRoom = repo.obtenerRendicionPorId(idCreada).first()!!
        assertEquals("CC-208 · Soporte Biomédico Sur", editadaEnRoom.centroCosto)
        assertEquals(RendicionEntity.MEDIO_DINERO_PROPIO, editadaEnRoom.medioPago)

        tecnicoVm.eliminarRendicion(idCreada)
        assertEquals(0, repo.obtenerTodasLasRendiciones().first().size)
    }
}
