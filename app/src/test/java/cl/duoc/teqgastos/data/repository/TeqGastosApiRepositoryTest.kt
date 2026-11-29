package cl.duoc.teqgastos.data.repository

import cl.duoc.teqgastos.data.local.entities.GastoEntity
import cl.duoc.teqgastos.data.local.entities.RendicionEntity
import cl.duoc.teqgastos.data.local.entities.UsuarioEntity
import cl.duoc.teqgastos.data.remote.api.MindicadorApiService
import cl.duoc.teqgastos.data.remote.api.NominatimApiService
import cl.duoc.teqgastos.data.remote.api.TeqGastosApiService
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeConfig
import cl.duoc.teqgastos.data.remote.core.AuthInterceptor
import cl.duoc.teqgastos.data.remote.core.InMemorySessionTokenProvider
import cl.duoc.teqgastos.data.remote.core.RetrofitClientFactory
import cl.duoc.teqgastos.data.remote.core.StaticNetworkMonitor
import cl.duoc.teqgastos.data.remote.core.UserAgentInterceptor
import cl.duoc.teqgastos.data.remote.datasource.GeocodingRemoteDataSource
import cl.duoc.teqgastos.data.remote.datasource.IndicadoresRemoteDataSource
import cl.duoc.teqgastos.data.remote.datasource.TeqGastosRemoteDataSource
import cl.duoc.teqgastos.domain.model.TasasCambio
import cl.duoc.teqgastos.utils.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
 * Pruebas unitarias integrales del patrón **Offline-First + APIs REST (ngrok / mindicador / Nominatim)**
 * en [TeqGastosRepository].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TeqGastosApiRepositoryTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var server: MockWebServer
    private lateinit var fakeDao: FakeTeqGastosDao
    private lateinit var networkMonitor: StaticNetworkMonitor
    private lateinit var tokenProvider: InMemorySessionTokenProvider
    private lateinit var repository: TeqGastosRepository

    private val usuarioOffline = UsuarioEntity(
        id = 1,
        nombre = "Carlos Muñoz",
        email = "tecnico@teqmed.cl",
        password = "123456",
        rol = UsuarioEntity.ROL_TECNICO,
        centroCostoAutorizado = "CC-104"
    )

    @Before
    fun setUp() = runTest {
        ApiRuntimeConfig.resetDefaults()
        server = MockWebServer()
        server.start()

        val baseUrl = server.url("/").toString()
        ApiRuntimeConfig.configureBackendEndpoint(baseUrl, disableMockOnSuccess = true)

        fakeDao = FakeTeqGastosDao()
        fakeDao.insertarUsuarios(listOf(usuarioOffline))
        networkMonitor = StaticNetworkMonitor(initialOnline = true)
        tokenProvider = InMemorySessionTokenProvider()

        val publicClient = RetrofitClientFactory.createOkHttpClient(
            interceptors = listOf(UserAgentInterceptor()),
            enableLogging = false
        )
        val corporateClient = RetrofitClientFactory.createOkHttpClient(
            interceptors = listOf(AuthInterceptor(tokenProvider)),
            enableLogging = false
        )

        val mindicadorService = RetrofitClientFactory.createRetrofit(baseUrl, publicClient)
            .create(MindicadorApiService::class.java)
        val nominatimService = RetrofitClientFactory.createRetrofit(baseUrl, publicClient)
            .create(NominatimApiService::class.java)
        val teqGastosService = RetrofitClientFactory.createRetrofit(baseUrl, corporateClient)
            .create(TeqGastosApiService::class.java)

        repository = TeqGastosRepository(
            dao = fakeDao,
            indicadoresRemote = IndicadoresRemoteDataSource(mindicadorService),
            geocodingRemote = GeocodingRemoteDataSource(nominatimService),
            teqGastosRemote = TeqGastosRemoteDataSource(teqGastosService),
            tokenProvider = tokenProvider,
            networkMonitor = networkMonitor
        )
    }

    @After
    fun tearDown() {
        ApiRuntimeConfig.resetDefaults()
        server.shutdown()
    }

    @Test
    fun sincronizarIndicadoresEconomicos_persisteCacheEnRoomYRespetaTtlYFallbackOffline() = runTest {
        val mindicadorJson = """
            {
              "fecha": "2026-11-23T12:00:00Z",
              "uf": { "valor": 38510.0, "fecha": "2026-11-23T03:00:00Z" },
              "dolar": { "valor": 970.0, "fecha": "2026-11-23T03:00:00Z" }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(mindicadorJson))

        // 1. Primera llamada online -> consulta API y guarda en Room
        val resLive = repository.sincronizarIndicadoresEconomicos(forzar = false)
        assertTrue(resLive is ApiResult.Success)
        assertFalse((resLive as ApiResult.Success).fromCache)
        assertEquals(38510.0, resLive.data.valorUfClp, 0.001)
        assertEquals(970.0, resLive.data.valorUsdClp, 0.001)
        assertEquals(1, server.requestCount)

        // Verifica persistencia reactiva en Room
        val tasasEnFlow = repository.tasasCambio.first()
        assertEquals(38510.0, tasasEnFlow.valorUfClp, 0.001)

        // 2. Segunda llamada dentro del TTL -> usa caché Room sin consumir red
        val resCache = repository.sincronizarIndicadoresEconomicos(forzar = false)
        assertTrue(resCache is ApiResult.Success && resCache.fromCache)
        assertEquals(1, server.requestCount)

        // 3. Sin internet -> retorna caché Room
        networkMonitor.setOnline(false)
        val resOffline = repository.sincronizarIndicadoresEconomicos(forzar = true)
        assertTrue(resOffline is ApiResult.Success && resOffline.fromCache)
        assertEquals(38510.0, (resOffline as ApiResult.Success).data.valorUfClp, 0.001)
    }

    @Test
    fun sincronizarIndicadoresEconomicos_offlineSinCacheRetornaDefaultOffline() = runTest {
        networkMonitor.setOnline(false)
        val res = repository.sincronizarIndicadoresEconomicos(forzar = true)
        assertTrue(res is ApiResult.Success)
        assertEquals(TasasCambio.DEFAULT_OFFLINE.valorUfClp, (res as ApiResult.Success).data.valorUfClp, 0.001)
    }

    @Test
    fun resolverDireccionGps_consultaNominatimOnlineYFallaConEleganciaOffline() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"display_name":"Aníbal Pinto 200, Concepción","address":{"road":"Aníbal Pinto","house_number":"200","city":"Concepción"}}"""
            )
        )
        val onlineRes = repository.resolverDireccionGps(-36.8270, -73.0503)
        assertTrue(onlineRes is ApiResult.Success)
        assertEquals("Aníbal Pinto 200, Concepción", (onlineRes as ApiResult.Success).data.direccionCorta)
        assertTrue(onlineRes.data.esDesdeApi)

        networkMonitor.setOnline(false)
        val offlineRes = repository.resolverDireccionGps(-36.8270, -73.0503)
        assertTrue(offlineRes is ApiResult.Success && offlineRes.fromCache)
        assertEquals("Concepción Centro, Biobío", (offlineRes as ApiResult.Success).data.direccionCorta)
    }

    @Test
    fun login_guardaTokenJwtOnline_rechaza401_yDegradaARoomOffline() = runTest {
        // 1. Login exitoso contra servidor REST / ngrok
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "access_token": "jwt_real_ngrok_token",
                  "token_type": "Bearer",
                  "expires_in": 3600,
                  "usuario": {
                    "id": 1,
                    "nombre": "Carlos Muñoz",
                    "email": "tecnico@teqmed.cl",
                    "rol": "TECNICO",
                    "centro_costo_autorizado": "CC-104"
                  }
                }
                """.trimIndent()
            )
        )
        val userOnline = repository.login("tecnico@teqmed.cl", "123456")
        assertNotNull(userOnline)
        assertEquals("jwt_real_ngrok_token", tokenProvider.getAccessToken())
        assertTrue(repository.hasActiveApiSession.value)

        // 2. HTTP 401 explícito rechaza login y limpia token
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"UNAUTHORIZED"}"""))
        val userUnauthorized = repository.login("tecnico@teqmed.cl", "clave_mala")
        assertNull(userUnauthorized)
        assertFalse(repository.hasActiveApiSession.value)

        // 3. Modo offline -> autentica localmente contra Room
        networkMonitor.setOnline(false)
        val userLocal = repository.login("tecnico@teqmed.cl", "123456")
        assertNotNull(userLocal)
        assertEquals("Carlos Muñoz", userLocal?.nombre)
    }

    @Test
    fun colaOfflineFirst_creaPendienteSinRedYSincronizaAlRecuperarConectividad() = runTest {
        // Crear rendición estando offline
        networkMonitor.setOnline(false)
        val idLocal = repository.crearRendicion(
            RendicionEntity(
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR
            )
        ).toInt()

        val antesSync = repository.obtenerRendicionPorId(idLocal).first()
        assertEquals(RendicionEntity.SYNC_PENDIENTE, antesSync?.syncStatus)
        assertNull(antesSync?.remoteId)

        // Recuperar red y sincronizar cola hacia backend / ngrok
        networkMonitor.setOnline(true)
        server.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """
                {
                  "id": 501,
                  "remote_id": "SRV-NGROK-501",
                  "tecnico_id": 1,
                  "nombre_tecnico": "Carlos Muñoz",
                  "centro_costo": "CC-104",
                  "medio_pago": "FONDO_POR_RENDIR",
                  "fecha_creacion": 1700000000000,
                  "monto_total_clp": 0.0,
                  "estado": "BORRADOR"
                }
                """.trimIndent()
            )
        )

        val syncRes = repository.sincronizarPendientesConServidor()
        assertTrue(syncRes is ApiResult.Success)
        assertEquals(1, (syncRes as ApiResult.Success).data)

        val despuesSync = repository.obtenerRendicionPorId(idLocal).first()
        assertEquals(RendicionEntity.SYNC_SINCRONIZADO, despuesSync?.syncStatus)
        assertEquals("SRV-NGROK-501", despuesSync?.remoteId)
    }

    @Test
    fun exportarLoteErpApi_marcaPagadasEnRoomYRetornaLoteRemoto() = runTest {
        networkMonitor.setOnline(false)
        val rId = repository.crearRendicion(
            RendicionEntity(
                tecnicoId = 1,
                nombreTecnico = "Paula Díaz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_DINERO_PROPIO,
                montoTotalClp = 18500.0,
                estado = RendicionEntity.ESTADO_APROBADA
            )
        ).toInt()

        networkMonitor.setOnline(true)
        // 1ra respuesta para PATCH estado de rendición + 2da respuesta para POST finanzas/erp/exportar
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "id": $rId,
                  "remote_id": "SRV-$rId",
                  "tecnico_id": 1,
                  "nombre_tecnico": "Paula Díaz",
                  "centro_costo": "CC-104",
                  "medio_pago": "DINERO_PROPIO",
                  "fecha_creacion": 1700000000000,
                  "monto_total_clp": 18500.0,
                  "estado": "PAGADA_ERP",
                  "codigo_pago_finanzas": "PAG-2026-0099"
                }
                """.trimIndent()
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "lote_id": "ERP-NGROK-99",
                  "codigo_pago_erp": "PAG-2026-0099",
                  "cantidad_procesada": 1,
                  "estado_erp": "PROCESADO_OK",
                  "fecha_procesamiento": "2026-11-23T15:00:00"
                }
                """.trimIndent()
            )
        )

        val res = repository.exportarLoteErpApi(listOf(rId), "PAG-2026-0099", 18500.0)
        assertTrue(res is ApiResult.Success)
        assertEquals("ERP-NGROK-99", (res as ApiResult.Success).data.loteId)

        val rendicionPagada = repository.obtenerRendicionPorId(rId).first()
        assertEquals(RendicionEntity.ESTADO_PAGADA_ERP, rendicionPagada?.estado)
        assertEquals("PAG-2026-0099", rendicionPagada?.codigoPagoFinanzas)
    }

    @Test
    fun descargarRendicionesDesdeServidor_preservaGastosLocalesYNoPisaCambiosPendientesSync() = runTest {
        networkMonitor.setOnline(false)
        val rIdSincronizada = repository.crearRendicion(
            RendicionEntity(
                id = 10,
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                estado = RendicionEntity.ESTADO_PENDIENTE_JEFATURA
            )
        ).toInt()
        repository.insertarGasto(
            GastoEntity(
                rendicionId = rIdSincronizada,
                rutProveedor = "76.123.456-7",
                folioBoleta = "44556",
                fechaGastoMillis = 1_700_000_000_000L,
                categoria = GastoEntity.CAT_ALIMENTACION,
                moneda = GastoEntity.MONEDA_CLP,
                montoOriginal = 14990.0,
                montoConvertidoClp = 14990.0,
                fotoUri = "content://boletas/local_foto.jpg",
                latitud = -36.8270,
                longitud = -73.0503,
                direccionGps = "Centro, Concepción"
            )
        )
        fakeDao.actualizarEstadoSincronizacion(
            rendicionId = rIdSincronizada,
            syncStatus = RendicionEntity.SYNC_SINCRONIZADO,
            remoteId = "SRV-REND-10",
            ultimaSincronizacionMillis = 1_700_000_000_000L
        )

        val rIdPendienteLocal = repository.crearRendicion(
            RendicionEntity(
                id = 11,
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                estado = RendicionEntity.ESTADO_APROBADA
            )
        ).toInt()

        // Servidor devuelve resumen sin lista de gastos en #10 y estado viejo en #11
        networkMonitor.setOnline(true)
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                [
                  {
                    "id": 10,
                    "remote_id": "SRV-REND-10",
                    "tecnico_id": 1,
                    "nombre_tecnico": "Carlos Muñoz",
                    "centro_costo": "CC-104",
                    "medio_pago": "FONDO_POR_RENDIR",
                    "fecha_creacion": 1700000000000,
                    "monto_total_clp": 0.0,
                    "estado": "APROBADA",
                    "comentario_revision": "Aprobado en servidor",
                    "gastos": []
                  },
                  {
                    "id": 11,
                    "remote_id": "SRV-REND-11",
                    "tecnico_id": 1,
                    "nombre_tecnico": "Carlos Muñoz",
                    "centro_costo": "CC-104",
                    "medio_pago": "FONDO_POR_RENDIR",
                    "fecha_creacion": 1700000000000,
                    "monto_total_clp": 0.0,
                    "estado": "BORRADOR",
                    "gastos": []
                  }
                ]
                """.trimIndent()
            )
        )

        val res = repository.descargarRendicionesDesdeServidor()
        assertTrue(res is ApiResult.Success)

        val gastosPreservados = repository.obtenerGastosPorRendicion(rIdSincronizada).first()
        assertEquals("No debe eliminar gastos locales al fusionar cabecera remota", 1, gastosPreservados.size)
        assertEquals("content://boletas/local_foto.jpg", gastosPreservados.first().fotoUri)

        val rendicion10 = repository.obtenerRendicionPorId(rIdSincronizada).first()
        assertEquals(RendicionEntity.ESTADO_APROBADA, rendicion10?.estado)
        assertEquals(14990.0, rendicion10?.montoTotalClp ?: 0.0, 0.001)

        val rendicion11 = repository.obtenerRendicionPorId(rIdPendienteLocal).first()
        assertEquals("No debe pisar cambios offline pendientes de subir", RendicionEntity.ESTADO_APROBADA, rendicion11?.estado)
    }

    @Test
    fun sincronizarPendientesConServidor_conRemoteIdExistente_ejecutaPatchEstadoSinDuplicarPost() = runTest {
        networkMonitor.setOnline(false)
        val rId = repository.crearRendicion(
            RendicionEntity(
                tecnicoId = 1,
                nombreTecnico = "Carlos Muñoz",
                centroCosto = "CC-104",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                estado = RendicionEntity.ESTADO_PENDIENTE_JEFATURA
            )
        ).toInt()
        fakeDao.actualizarEstadoSincronizacion(
            rendicionId = rId,
            syncStatus = RendicionEntity.SYNC_SINCRONIZADO,
            remoteId = "SRV-NGROK-777",
            ultimaSincronizacionMillis = 1_700_000_000_000L
        )

        // Jefatura aprueba estando offline -> queda PENDIENTE_SYNC pero conserva SRV-NGROK-777
        repository.resolverRevisionJefatura(
            rendicionId = rId,
            nuevoEstado = RendicionEntity.ESTADO_APROBADA,
            comentarioRevision = "Aprobado offline"
        )
        assertEquals(RendicionEntity.SYNC_PENDIENTE, repository.obtenerRendicionPorId(rId).first()?.syncStatus)

        networkMonitor.setOnline(true)
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "id": 777,
                  "remote_id": "SRV-NGROK-777",
                  "tecnico_id": 1,
                  "nombre_tecnico": "Carlos Muñoz",
                  "centro_costo": "CC-104",
                  "medio_pago": "FONDO_POR_RENDIR",
                  "fecha_creacion": 1700000000000,
                  "monto_total_clp": 0.0,
                  "estado": "APROBADA",
                  "comentario_revision": "Aprobado offline"
                }
                """.trimIndent()
            )
        )

        val syncRes = repository.sincronizarPendientesConServidor()
        assertTrue(syncRes is ApiResult.Success)
        val req = server.takeRequest()
        assertEquals("PATCH", req.method)
        assertEquals("/rendiciones/777/estado", req.path)
        assertEquals(RendicionEntity.SYNC_SINCRONIZADO, repository.obtenerRendicionPorId(rId).first()?.syncStatus)
    }
}
