package cl.duoc.teqgastos.data.repository

import cl.duoc.teqgastos.data.local.dao.TeqGastosDao
import cl.duoc.teqgastos.data.local.entities.GastoEntity
import cl.duoc.teqgastos.data.local.entities.RendicionEntity
import cl.duoc.teqgastos.data.local.entities.UsuarioEntity
import cl.duoc.teqgastos.data.remote.core.ApiConfig
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeConfig
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeSettings
import cl.duoc.teqgastos.data.remote.core.NetworkMonitor
import cl.duoc.teqgastos.data.remote.core.SessionTokenProvider
import cl.duoc.teqgastos.data.remote.core.StaticNetworkMonitor
import cl.duoc.teqgastos.data.remote.datasource.GeocodingRemoteDataSource
import cl.duoc.teqgastos.data.remote.datasource.IndicadoresRemoteDataSource
import cl.duoc.teqgastos.data.remote.datasource.TeqGastosRemoteDataSource
import cl.duoc.teqgastos.data.remote.dto.ApiHealthDto
import cl.duoc.teqgastos.data.remote.dto.ErpExportRequestDto
import cl.duoc.teqgastos.data.remote.dto.ErpExportResponseDto
import cl.duoc.teqgastos.data.remote.mapper.IndicadoresMapper
import cl.duoc.teqgastos.data.remote.mapper.RendicionMapper
import cl.duoc.teqgastos.domain.model.CatalogosFormulario
import cl.duoc.teqgastos.domain.model.TasasCambio
import cl.duoc.teqgastos.domain.model.UbicacionResuelta
import cl.duoc.teqgastos.utils.NativeResourcesHelper
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * Repositorio único de verdad (Single Source of Truth) con arquitectura **Offline-First + APIs REST**.
 *
 * Coordina:
 * - Persistencia local reactiva en Room SQLite ([TeqGastosDao])
 * - API pública real `mindicador.cl` para tasas UF y USD en vivo con caché local en Room
 * - API pública real `OpenStreetMap Nominatim` para convertir GPS en direcciones reales
 * - API REST corporativa de TeqGastos (túnel **ngrok**, servidor externo o `TeqGastosMockInterceptor`)
 */
class TeqGastosRepository(
    private val dao: TeqGastosDao,
    private val indicadoresRemote: IndicadoresRemoteDataSource? = null,
    private val geocodingRemote: GeocodingRemoteDataSource? = null,
    private val teqGastosRemote: TeqGastosRemoteDataSource? = null,
    private val tokenProvider: SessionTokenProvider? = null,
    private val networkMonitor: NetworkMonitor = StaticNetworkMonitor(true)
) {

    // =========================================================================
    // 0. FLUJOS OBSERVABLES DE CONECTIVIDAD, CONFIGURACIÓN API Y TASAS UF/USD
    // =========================================================================

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val hasActiveApiSession: StateFlow<Boolean> =
        tokenProvider?.hasActiveToken ?: MutableStateFlow(false)

    val apiRuntimeSettings: StateFlow<ApiRuntimeSettings> = ApiRuntimeConfig.settings

    private val _catalogosFormulario = MutableStateFlow(CatalogosFormulario.DEFAULT_OFFLINE)
    /** Catálogos dinámicos para poblar todos los Combo Boxes desde la API (`GET /api/v1/catalogos`). */
    val catalogosFormulario: StateFlow<CatalogosFormulario> = _catalogosFormulario.asStateFlow()

    private val teqRutaFallbackSequence = AtomicInteger(5020)

    private fun extraerIdRemoto(rendicion: RendicionEntity): Int {
        val remote = rendicion.remoteId?.trim().orEmpty()
        if (remote.isNotEmpty()) {
            Regex("(\\d+)$").find(remote)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        }
        return rendicion.id
    }

    /**
     * Flujo reactivo de tasas UF/USD desde la caché local de Room (con fallback por defecto offline).
     */
    val tasasCambio: Flow<TasasCambio> = dao.obtenerIndicadoresCache().map { cache ->
        if (cache != null) {
            IndicadoresMapper.fromCacheEntity(cache, esEnVivo = true)
        } else {
            TasasCambio.DEFAULT_OFFLINE
        }
    }

    // =========================================================================
    // 1. AUTENTICACIÓN HÍBRIDA (API JWT / ngrok + FALLBACK ROOM OFFLINE)
    // =========================================================================

    /**
     * Autentica primero contra la API REST (`/auth/login`) para obtener el token JWT cuando existe
     * conectividad y data source remoto. Si la API rechaza con HTTP 401 retorna `null`.
     * Ante fallos de red/sin conexión, degrada elegantemente a la tabla `usuarios` de Room.
     */
    suspend fun login(email: String, password: String): UsuarioEntity? {
        val emailLimpio = email.trim()
        val remote = teqGastosRemote
        if (remote != null && (ApiRuntimeConfig.useMockBackend || networkMonitor.isCurrentlyOnline())) {
            when (val res = remote.login(emailLimpio, password)) {
                is ApiResult.Success -> {
                    tokenProvider?.saveAccessToken(res.data.accessToken)
                    val usuarioEntity = RendicionMapper.usuarioDtoToEntity(
                        dto = res.data.usuario,
                        passwordLocal = password
                    )
                    // Sincroniza el usuario en Room si no existía aún
                    if (dao.obtenerUsuarioPorId(usuarioEntity.id) == null) {
                        dao.insertarUsuarios(listOf(usuarioEntity))
                    }
                    return usuarioEntity
                }

                is ApiResult.Error.HttpError -> {
                    if (res.code == 401 || res.code == 403) {
                        tokenProvider?.clearToken()
                        return null
                    }
                    // Ante HTTP 5xx o 404 de un backend temporalmente caído, cae a Room Offline-First
                }

                is ApiResult.Error -> {
                    // Sin red / timeout -> fallback automático a Room local
                }
            }
        }
        return dao.login(emailLimpio, password)
    }

    fun cerrarSesionRemota() {
        tokenProvider?.clearToken()
    }

    suspend fun obtenerUsuarioPorId(usuarioId: Int): UsuarioEntity? {
        return dao.obtenerUsuarioPorId(usuarioId)
    }

    // =========================================================================
    // 2. APIS PÚBLICAS REALES: INDICADORES UF/USD (mindicador.cl) Y GEOCODING
    // =========================================================================

    /**
     * Sincroniza las tasas diarias UF y USD desde `https://mindicador.cl/api` y las guarda en Room.
     * Si la caché aún está vigente (y `forzar == false`) o no hay conectividad, devuelve el respaldo local.
     */
    suspend fun sincronizarIndicadoresEconomicos(
        forzar: Boolean = false,
        ahoraMillis: Long = System.currentTimeMillis()
    ): ApiResult<TasasCambio> {
        val cacheActual = dao.obtenerIndicadoresCacheSync()
        if (!forzar && cacheActual != null &&
            (ahoraMillis - cacheActual.actualizadoEnMillis) < ApiConfig.INDICADORES_CACHE_TTL_MILLIS
        ) {
            return ApiResult.Success(
                data = IndicadoresMapper.fromCacheEntity(cacheActual, esEnVivo = true),
                fromCache = true,
                source = "Caché Room (mindicador.cl)"
            )
        }

        val remote = indicadoresRemote
        if (remote != null && networkMonitor.isCurrentlyOnline()) {
            when (val res = remote.obtenerTasasCambioEnVivo()) {
                is ApiResult.Success -> {
                    dao.guardarIndicadoresCache(IndicadoresMapper.toCacheEntity(res.data))
                    return res
                }

                is ApiResult.Error -> {
                    return devolverFallbackTasas(cacheActual, res)
                }
            }
        }

        return if (cacheActual != null) {
            ApiResult.Success(
                data = IndicadoresMapper.fromCacheEntity(cacheActual, esEnVivo = false),
                fromCache = true,
                source = "Caché Offline Room"
            )
        } else {
            ApiResult.Success(
                data = TasasCambio.DEFAULT_OFFLINE,
                fromCache = true,
                source = "Respaldo Offline TEQMED"
            )
        }
    }

    private fun devolverFallbackTasas(
        cacheActual: cl.duoc.teqgastos.data.local.entities.IndicadorCacheEntity?,
        errorOriginal: ApiResult.Error
    ): ApiResult<TasasCambio> {
        return if (cacheActual != null) {
            ApiResult.Success(
                data = IndicadoresMapper.fromCacheEntity(cacheActual, esEnVivo = false),
                fromCache = true,
                source = "Caché Offline (error red: ${errorOriginal.message})"
            )
        } else {
            ApiResult.Success(
                data = TasasCambio.DEFAULT_OFFLINE,
                fromCache = true,
                source = "Respaldo Offline TEQMED"
            )
        }
    }

    /**
     * Convierte coordenadas GPS en una dirección legible usando OpenStreetMap Nominatim API
     * con fallback seguro offline si no hay internet.
     */
    suspend fun resolverDireccionGps(
        latitud: Double,
        longitud: Double
    ): ApiResult<UbicacionResuelta> {
        val remote = geocodingRemote
        if (remote != null && networkMonitor.isCurrentlyOnline()) {
            when (val res = remote.resolverDireccion(latitud, longitud)) {
                is ApiResult.Success -> return res
                is ApiResult.Error -> Unit // Continúa hacia fallback offline
            }
        }
        return ApiResult.Success(
            data = UbicacionResuelta.fallback(latitud, longitud),
            fromCache = true,
            source = "Fallback Offline GPS"
        )
    }

    // =========================================================================
    // 3. CONSULTAS REACTIVAS DE RENDICIONES (FLOW)
    // =========================================================================

    fun obtenerRendicionesPorRol(usuario: UsuarioEntity): Flow<List<RendicionEntity>> {
        return when (usuario.rol) {
            UsuarioEntity.ROL_TECNICO -> dao.obtenerRendicionesPorTecnico(usuario.id)
            UsuarioEntity.ROL_JEFATURA -> dao.obtenerRendicionesPorEstados(
                listOf(
                    RendicionEntity.ESTADO_PENDIENTE_JEFATURA,
                    RendicionEntity.ESTADO_APROBADA,
                    RendicionEntity.ESTADO_OBSERVADA,
                    RendicionEntity.ESTADO_RECHAZADA,
                    RendicionEntity.ESTADO_PAGADA_ERP
                )
            )
            UsuarioEntity.ROL_FINANZAS -> dao.obtenerRendicionesPorEstados(
                listOf(
                    RendicionEntity.ESTADO_APROBADA,
                    RendicionEntity.ESTADO_PAGADA_ERP
                )
            )
            else -> dao.obtenerTodasLasRendiciones()
        }
    }

    fun obtenerTodasLasRendiciones(): Flow<List<RendicionEntity>> =
        dao.obtenerTodasLasRendiciones()

    fun obtenerRendicionesPorTecnico(tecnicoId: Int): Flow<List<RendicionEntity>> =
        dao.obtenerRendicionesPorTecnico(tecnicoId)

    fun obtenerRendicionesPorEstado(estado: String): Flow<List<RendicionEntity>> =
        dao.obtenerRendicionesPorEstado(estado)

    fun obtenerRendicionesPorEstados(estados: List<String>): Flow<List<RendicionEntity>> =
        dao.obtenerRendicionesPorEstados(estados)

    fun obtenerRendicionPorId(rendicionId: Int): Flow<RendicionEntity?> =
        dao.obtenerRendicionPorId(rendicionId)

    // =========================================================================
    // 4. GESTIÓN OFFLINE-FIRST DE RENDICIONES Y GASTOS + SYNC API REST
    // =========================================================================

    fun obtenerGastosPorRendicion(rendicionId: Int): Flow<List<GastoEntity>> =
        dao.obtenerGastosPorRendicion(rendicionId)

    fun obtenerTodosLosGastos(): Flow<List<GastoEntity>> =
        dao.obtenerTodosLosGastos()

    suspend fun crearRendicion(rendicion: RendicionEntity): Long {
        val localId = dao.insertarRendicion(
            rendicion.copy(syncStatus = RendicionEntity.SYNC_PENDIENTE)
        )
        sincronizarRendicionRemota(localId.toInt())
        return localId
    }

    /**
     * Operación UPDATE de CRUD: actualiza Centro de Costo y Medio de Pago de una carpeta en Room
     * y replica el cambio vía `PUT /rendiciones/{id}` en los microservicios Spring Boot / ngrok / Mock.
     */
    suspend fun actualizarDatosRendicion(
        rendicionId: Int,
        nuevoCentroCosto: String,
        nuevoMedioPago: String
    ) {
        val existente = dao.obtenerRendicionPorIdSync(rendicionId) ?: return
        val actualizadaLocal = existente.copy(
            centroCosto = nuevoCentroCosto.trim(),
            medioPago = nuevoMedioPago.trim(),
            syncStatus = RendicionEntity.SYNC_PENDIENTE
        )
        dao.actualizarRendicion(actualizadaLocal)

        val remote = teqGastosRemote ?: return
        if (!ApiRuntimeConfig.useMockBackend && !networkMonitor.isCurrentlyOnline()) return

        val idRemoto = extraerIdRemoto(actualizadaLocal)
        when (
            remote.actualizarRendicion(
                rendicionId = idRemoto,
                centroCosto = actualizadaLocal.centroCosto,
                medioPago = actualizadaLocal.medioPago,
                estado = actualizadaLocal.estado,
                comentarioRevision = actualizadaLocal.comentarioRevision
            )
        ) {
            is ApiResult.Success -> {
                dao.actualizarEstadoSincronizacion(
                    rendicionId = rendicionId,
                    syncStatus = RendicionEntity.SYNC_SINCRONIZADO,
                    remoteId = actualizadaLocal.remoteId,
                    ultimaSincronizacionMillis = System.currentTimeMillis()
                )
            }

            is ApiResult.Error -> {
                dao.actualizarEstadoSincronizacion(
                    rendicionId = rendicionId,
                    syncStatus = RendicionEntity.SYNC_PENDIENTE,
                    remoteId = actualizadaLocal.remoteId,
                    ultimaSincronizacionMillis = System.currentTimeMillis()
                )
            }
        }
    }

    /**
     * Operación DELETE de CRUD: elimina una carpeta de rendición completa en Room (incluyendo sus boletas
     * por cascada) y notifica `DELETE /rendiciones/{id}` al microservicio remoto.
     */
    suspend fun eliminarRendicionCompleta(rendicionId: Int) {
        val existente = dao.obtenerRendicionPorIdSync(rendicionId)
        dao.eliminarRendicion(rendicionId)

        val remote = teqGastosRemote
        if (remote != null && existente != null && (ApiRuntimeConfig.useMockBackend || networkMonitor.isCurrentlyOnline())) {
            val idRemoto = extraerIdRemoto(existente)
            remote.eliminarRendicion(idRemoto)
        }
    }

    /**
     * Crea una rendición y su gasto asociado primero en Room (Offline-First) y luego sincroniza
     * con la API REST / ngrok si existe conectividad.
     */
    suspend fun registrarRendicionConGasto(
        tecnicoId: Int,
        nombreTecnico: String,
        centroCosto: String,
        medioPago: String = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
        rutProveedor: String,
        folioBoleta: String,
        fechaGastoMillis: Long,
        categoria: String,
        moneda: String,
        montoOriginal: Double,
        montoConvertidoClp: Double,
        fotoUri: String?,
        latitud: Double?,
        longitud: Double?,
        direccionGps: String? = null,
        origenTeqRuta: Boolean = false
    ): Long {
        val rendicionId = dao.insertarRendicion(
            RendicionEntity(
                tecnicoId = tecnicoId,
                nombreTecnico = nombreTecnico,
                centroCosto = centroCosto,
                medioPago = medioPago,
                fechaCreacion = fechaGastoMillis,
                montoTotalClp = montoConvertidoClp,
                estado = RendicionEntity.ESTADO_PENDIENTE_JEFATURA,
                syncStatus = RendicionEntity.SYNC_PENDIENTE
            )
        ).toInt()

        dao.insertarGasto(
            GastoEntity(
                rendicionId = rendicionId,
                rutProveedor = rutProveedor,
                folioBoleta = folioBoleta,
                fechaGastoMillis = fechaGastoMillis,
                categoria = categoria,
                moneda = moneda,
                montoOriginal = montoOriginal,
                montoConvertidoClp = montoConvertidoClp,
                fotoUri = fotoUri,
                latitud = latitud,
                longitud = longitud,
                direccionGps = direccionGps,
                origenTeqRuta = origenTeqRuta
            )
        )
        dao.recalcularMontoTotalRendicion(rendicionId)
        sincronizarRendicionRemota(rendicionId)
        return rendicionId.toLong()
    }

    /**
     * Inserta un nuevo gasto en Room, recalcula el total y replica el ítem en la API REST.
     */
    suspend fun insertarGasto(gasto: GastoEntity): Long {
        val idGenerado = dao.insertarGasto(gasto)
        dao.recalcularMontoTotalRendicion(gasto.rendicionId)

        val remote = teqGastosRemote
        if (remote != null && (ApiRuntimeConfig.useMockBackend || networkMonitor.isCurrentlyOnline())) {
            val rendicionLocal = dao.obtenerRendicionPorIdSync(gasto.rendicionId)
            val idRemotoDestino = rendicionLocal?.let(::extraerIdRemoto) ?: gasto.rendicionId
            val dto = RendicionMapper.gastoEntityToDto(
                gasto.copy(id = idGenerado.toInt(), rendicionId = idRemotoDestino)
            )
            when (remote.registrarGasto(idRemotoDestino, dto)) {
                is ApiResult.Success -> {
                    dao.actualizarEstadoSincronizacion(
                        rendicionId = gasto.rendicionId,
                        syncStatus = RendicionEntity.SYNC_SINCRONIZADO,
                        remoteId = null,
                        ultimaSincronizacionMillis = System.currentTimeMillis()
                    )
                }

                is ApiResult.Error -> {
                    dao.actualizarEstadoSincronizacion(
                        rendicionId = gasto.rendicionId,
                        syncStatus = RendicionEntity.SYNC_PENDIENTE,
                        remoteId = null,
                        ultimaSincronizacionMillis = System.currentTimeMillis()
                    )
                }
            }
        }
        return idGenerado
    }

    /**
     * Elimina un gasto localmente, recalcula el total y notifica el DELETE a la API REST.
     */
    suspend fun eliminarGasto(gastoId: Int, rendicionId: Int) {
        dao.eliminarGastoPorId(gastoId)
        dao.recalcularMontoTotalRendicion(rendicionId)

        val remote = teqGastosRemote
        if (remote != null && (ApiRuntimeConfig.useMockBackend || networkMonitor.isCurrentlyOnline())) {
            val rendicionLocal = dao.obtenerRendicionPorIdSync(rendicionId)
            val idRemotoDestino = rendicionLocal?.let(::extraerIdRemoto) ?: rendicionId
            remote.eliminarGasto(rendicionId = idRemotoDestino, gastoId = gastoId)
        }
    }

    suspend fun existeBoletaDuplicada(
        rutProveedor: String,
        folioBoleta: String,
        montoOriginal: Double
    ): Boolean {
        return dao.existeBoletaDuplicada(
            rutProveedor = rutProveedor,
            folioBoleta = folioBoleta,
            montoOriginal = montoOriginal
        )
    }

    // =========================================================================
    // 5. INTEGRACIÓN API TEQRUTA Y SINCRONIZACIÓN CON SERVIDOR / NGROK
    // =========================================================================

    /**
     * Consulta `GET /teqruta/traslados/ultimo` vía Retrofit (con fallback offline a Concepción)
     * e inserta automáticamente los ítems de Peaje y Combustible en la rendición indicada.
     */
    suspend fun importarTrasladoTeqRutaApi(
        tecnicoId: Int,
        rendicionId: Int
    ): ApiResult<List<GastoEntity>> {
        val remote = teqGastosRemote
        var fuente = "Respaldo Offline TeqRuta"
        var desdeCache = true
        val gastosAInsertar: List<GastoEntity> =
            if (remote != null && (ApiRuntimeConfig.useMockBackend || networkMonitor.isCurrentlyOnline())) {
                when (val res = remote.obtenerUltimoTrasladoTeqRuta(tecnicoId)) {
                    is ApiResult.Success -> {
                        fuente = if (ApiRuntimeConfig.useMockBackend) {
                            "API TeqRuta (Mock REST)"
                        } else {
                            "API TeqRuta (${ApiRuntimeConfig.backendBaseUrl})"
                        }
                        desdeCache = false
                        RendicionMapper.teqRutaDtoToGastos(res.data, rendicionId)
                    }

                    is ApiResult.Error -> crearTrasladoTeqRutaFallback(rendicionId)
                }
            } else {
                crearTrasladoTeqRutaFallback(rendicionId)
            }

        gastosAInsertar.forEach { gasto ->
            insertarGasto(gasto)
        }
        return ApiResult.Success(data = gastosAInsertar, fromCache = desdeCache, source = fuente)
    }

    private fun crearTrasladoTeqRutaFallback(rendicionId: Int): List<GastoEntity> {
        val ahora = System.currentTimeMillis()
        val sufijoFolio = teqRutaFallbackSequence.incrementAndGet()
        return listOf(
            GastoEntity(
                rendicionId = rendicionId,
                rutProveedor = "76.543.210-K",
                folioBoleta = "80$sufijoFolio",
                fechaGastoMillis = ahora,
                categoria = GastoEntity.CAT_PEAJE_ESTACIONAMIENTO,
                moneda = GastoEntity.MONEDA_CLP,
                montoOriginal = 4800.0,
                montoConvertidoClp = 4800.0,
                fotoUri = "content://cl.duoc.teqgastos.fileprovider/boletas_cache/teqruta_peaje_$sufijoFolio.jpg",
                latitud = NativeResourcesHelper.DEFAULT_LAT_CONCEPCION,
                longitud = NativeResourcesHelper.DEFAULT_LON_CONCEPCION,
                direccionGps = "Autopista Concepción - Talcahuano, Biobío",
                origenTeqRuta = true
            ),
            GastoEntity(
                rendicionId = rendicionId,
                rutProveedor = "99.520.000-7",
                folioBoleta = "90$sufijoFolio",
                fechaGastoMillis = ahora,
                categoria = GastoEntity.CAT_COMBUSTIBLE,
                moneda = GastoEntity.MONEDA_CLP,
                montoOriginal = 22500.0,
                montoConvertidoClp = 22500.0,
                fotoUri = "content://cl.duoc.teqgastos.fileprovider/boletas_cache/teqruta_combustible_$sufijoFolio.jpg",
                latitud = NativeResourcesHelper.DEFAULT_LAT_CONCEPCION,
                longitud = NativeResourcesHelper.DEFAULT_LON_CONCEPCION,
                direccionGps = "Autopista Concepción - Talcahuano, Biobío",
                origenTeqRuta = true
            )
        )
    }

    /**
     * Empuja hacia la API REST / ngrok todas las rendiciones marcadas como `PENDIENTE_SYNC` o `ERROR_SYNC`.
     * - Si la rendición aún no tiene `remoteId`, la crea en el servidor (`POST /rendiciones`) con sus gastos.
     * - Si ya cuenta con `remoteId`, sincroniza su estado/comentario/código ERP (`PATCH /rendiciones/{id}/estado`)
     *   sin duplicar el registro remoto.
     */
    suspend fun sincronizarPendientesConServidor(): ApiResult<Int> {
        val remote = teqGastosRemote
            ?: return ApiResult.Error.NetworkError("Cliente REST corporativo no inicializado.")

        if (!ApiRuntimeConfig.useMockBackend && !networkMonitor.isCurrentlyOnline()) {
            return ApiResult.Error.NetworkError("Sin conexión a internet. Las rendiciones se mantienen seguras en Room.")
        }

        val pendientes = dao.obtenerRendicionesPorSyncEstados(
            listOf(RendicionEntity.SYNC_PENDIENTE, RendicionEntity.SYNC_ERROR)
        )
        if (pendientes.isEmpty()) {
            return ApiResult.Success(data = 0, fromCache = false, source = "TeqGastos API")
        }

        var sincronizadas = 0
        var ultimoError: ApiResult.Error? = null

        for (rendicion in pendientes) {
            if (rendicion.remoteId.isNullOrBlank()) {
                val gastos = dao.obtenerGastosPorRendicionSync(rendicion.id)
                val request = RendicionMapper.rendicionEntityToCreateRequest(rendicion, gastos)
                when (val res = remote.crearRendicion(request)) {
                    is ApiResult.Success -> {
                        val nuevoRemoteId = res.data.remoteId ?: "SRV-REND-${res.data.id}"
                        if (rendicion.comentarioRevision != null || rendicion.codigoPagoFinanzas != null) {
                            remote.actualizarEstadoRendicion(
                                rendicionId = res.data.id,
                                nuevoEstado = rendicion.estado,
                                comentarioRevision = rendicion.comentarioRevision,
                                codigoPagoFinanzas = rendicion.codigoPagoFinanzas
                            )
                        }
                        dao.actualizarEstadoSincronizacion(
                            rendicionId = rendicion.id,
                            syncStatus = RendicionEntity.SYNC_SINCRONIZADO,
                            remoteId = nuevoRemoteId,
                            ultimaSincronizacionMillis = System.currentTimeMillis()
                        )
                        sincronizadas++
                    }

                    is ApiResult.Error -> {
                        dao.actualizarEstadoSincronizacion(
                            rendicionId = rendicion.id,
                            syncStatus = RendicionEntity.SYNC_ERROR,
                            remoteId = null,
                            ultimaSincronizacionMillis = System.currentTimeMillis()
                        )
                        ultimoError = res
                    }
                }
            } else {
                val idRemoto = extraerIdRemoto(rendicion)
                when (
                    val res = remote.actualizarEstadoRendicion(
                        rendicionId = idRemoto,
                        nuevoEstado = rendicion.estado,
                        comentarioRevision = rendicion.comentarioRevision,
                        codigoPagoFinanzas = rendicion.codigoPagoFinanzas
                    )
                ) {
                    is ApiResult.Success -> {
                        dao.actualizarEstadoSincronizacion(
                            rendicionId = rendicion.id,
                            syncStatus = RendicionEntity.SYNC_SINCRONIZADO,
                            remoteId = rendicion.remoteId,
                            ultimaSincronizacionMillis = System.currentTimeMillis()
                        )
                        sincronizadas++
                    }

                    is ApiResult.Error -> {
                        dao.actualizarEstadoSincronizacion(
                            rendicionId = rendicion.id,
                            syncStatus = RendicionEntity.SYNC_ERROR,
                            remoteId = rendicion.remoteId,
                            ultimaSincronizacionMillis = System.currentTimeMillis()
                        )
                        ultimoError = res
                    }
                }
            }
        }

        return if (ultimoError != null && sincronizadas == 0) {
            ultimoError
        } else {
            ApiResult.Success(
                data = sincronizadas,
                fromCache = false,
                source = if (ApiRuntimeConfig.useMockBackend) "API Mock REST" else ApiRuntimeConfig.backendBaseUrl
            )
        }
    }

    /**
     * Descarga rendiciones desde el backend REST / ngrok (`GET /rendiciones`) y las fusiona de forma
     * segura en Room sin disparar `ON DELETE CASCADE` sobre las boletas locales ni sobrescribir
     * cambios offline pendientes de envío (`PENDIENTE_SYNC`).
     */
    suspend fun descargarRendicionesDesdeServidor(
        rol: String? = null,
        estado: String? = null
    ): ApiResult<Int> {
        val remote = teqGastosRemote
            ?: return ApiResult.Error.NetworkError("Cliente REST corporativo no inicializado.")

        if (!ApiRuntimeConfig.useMockBackend && !networkMonitor.isCurrentlyOnline()) {
            return ApiResult.Error.NetworkError("Sin conexión a internet para consultar el servidor.")
        }

        return when (val res = remote.obtenerRendiciones(rol = rol, estado = estado)) {
            is ApiResult.Success -> {
                val ahora = System.currentTimeMillis()
                res.data.forEach { dto ->
                    val remoteKey = dto.remoteId?.takeIf { it.isNotBlank() } ?: "SRV-REND-${dto.id}"
                    val porRemoteId = dao.obtenerRendicionPorRemoteIdSync(remoteKey)
                    val porIdLocal = if (porRemoteId == null && dto.id > 0) {
                        dao.obtenerRendicionPorIdSync(dto.id)?.takeIf { local ->
                            local.remoteId.isNullOrBlank() || local.remoteId == remoteKey
                        }
                    } else {
                        null
                    }
                    val existente = porRemoteId ?: porIdLocal

                    if (existente != null) {
                        // Respeta la cola Offline-First: no sobrescribe cambios locales pendientes de subir
                        if (existente.syncStatus != RendicionEntity.SYNC_PENDIENTE) {
                            val gastosExistentes = dao.obtenerGastosPorRendicionSync(existente.id)
                            var seInsertaronGastosNuevos = false
                            dto.gastos.forEach { gastoDto ->
                                val yaExisteEnRendicion = gastosExistentes.any { g ->
                                    (gastoDto.id > 0 && g.id == gastoDto.id) ||
                                        (g.rutProveedor.equals(gastoDto.rutProveedor.trim(), ignoreCase = true) &&
                                            g.folioBoleta.equals(gastoDto.folioBoleta.trim(), ignoreCase = true) &&
                                            abs(g.montoOriginal - gastoDto.montoOriginal) < 0.01)
                                }
                                if (!yaExisteEnRendicion) {
                                    dao.insertarGasto(
                                        RendicionMapper.gastoDtoToEntity(
                                            dto = gastoDto.copy(id = 0),
                                            rendicionIdOverride = existente.id
                                        )
                                    )
                                    seInsertaronGastosNuevos = true
                                }
                            }

                            val montoActualizado = if (gastosExistentes.isNotEmpty() && dto.gastos.isEmpty() && dto.montoTotalClp == 0.0) {
                                existente.montoTotalClp
                            } else {
                                dto.montoTotalClp
                            }

                            dao.actualizarRendicion(
                                existente.copy(
                                    nombreTecnico = dto.nombreTecnico,
                                    centroCosto = dto.centroCosto,
                                    medioPago = dto.medioPago,
                                    montoTotalClp = montoActualizado,
                                    estado = dto.estado,
                                    comentarioRevision = dto.comentarioRevision ?: existente.comentarioRevision,
                                    codigoPagoFinanzas = dto.codigoPagoFinanzas ?: existente.codigoPagoFinanzas,
                                    syncStatus = RendicionEntity.SYNC_SINCRONIZADO,
                                    remoteId = remoteKey,
                                    ultimaSincronizacionMillis = ahora
                                )
                            )

                            if (seInsertaronGastosNuevos || dto.gastos.isNotEmpty()) {
                                dao.recalcularMontoTotalRendicion(existente.id)
                            }
                        }
                    } else {
                        val idDisponible = if (dto.id > 0 && dao.obtenerRendicionPorIdSync(dto.id) == null) {
                            dto.id
                        } else {
                            0
                        }
                        val nuevaEntity = RendicionMapper.rendicionDtoToEntity(
                            dto = dto.copy(id = idDisponible, remoteId = remoteKey),
                            ahoraMillis = ahora
                        )
                        val idLocal = dao.insertarRendicion(nuevaEntity).toInt()
                        dto.gastos.forEach { gastoDto ->
                            val yaExisteBoleta = dao.existeBoletaDuplicada(
                                rutProveedor = gastoDto.rutProveedor,
                                folioBoleta = gastoDto.folioBoleta,
                                montoOriginal = gastoDto.montoOriginal
                            )
                            if (!yaExisteBoleta) {
                                dao.insertarGasto(
                                    RendicionMapper.gastoDtoToEntity(
                                        dto = gastoDto.copy(id = 0),
                                        rendicionIdOverride = idLocal
                                    )
                                )
                            }
                        }
                        if (dto.gastos.isNotEmpty()) {
                            dao.recalcularMontoTotalRendicion(idLocal)
                        }
                    }
                }
                ApiResult.Success(
                    data = res.data.size,
                    fromCache = false,
                    source = res.source
                )
            }

            is ApiResult.Error -> res
        }
    }

    private suspend fun sincronizarRendicionRemota(rendicionId: Int) {
        val remote = teqGastosRemote ?: return
        if (!ApiRuntimeConfig.useMockBackend && !networkMonitor.isCurrentlyOnline()) return

        val rendicion = dao.obtenerRendicionPorIdSync(rendicionId) ?: return
        val gastos = dao.obtenerGastosPorRendicionSync(rendicionId)
        val req = RendicionMapper.rendicionEntityToCreateRequest(rendicion, gastos)

        when (val res = remote.crearRendicion(req)) {
            is ApiResult.Success -> {
                dao.actualizarEstadoSincronizacion(
                    rendicionId = rendicionId,
                    syncStatus = RendicionEntity.SYNC_SINCRONIZADO,
                    remoteId = res.data.remoteId ?: "SRV-REND-${res.data.id}",
                    ultimaSincronizacionMillis = System.currentTimeMillis()
                )
            }

            is ApiResult.Error -> {
                dao.actualizarEstadoSincronizacion(
                    rendicionId = rendicionId,
                    syncStatus = RendicionEntity.SYNC_PENDIENTE,
                    remoteId = null,
                    ultimaSincronizacionMillis = System.currentTimeMillis()
                )
            }
        }
    }

    // =========================================================================
    // 6. TRANSICIONES DE ESTADO (FLUJO DE APROBACIÓN Y PAGO ERP)
    // =========================================================================

    suspend fun actualizarEstadoRendicion(
        rendicionId: Int,
        nuevoEstado: String,
        comentarioRevision: String? = null,
        codigoPagoFinanzas: String? = null
    ) {
        dao.actualizarEstadoRendicion(
            rendicionId = rendicionId,
            nuevoEstado = nuevoEstado,
            comentarioRevision = comentarioRevision,
            codigoPagoFinanzas = codigoPagoFinanzas
        )
        sincronizarEstadoRemoto(
            rendicionId = rendicionId,
            nuevoEstado = nuevoEstado,
            comentarioRevision = comentarioRevision,
            codigoPagoFinanzas = codigoPagoFinanzas
        )
    }

    /** Acción de TÉCNICO: Envía una rendición (BORRADOR u OBSERVADA) a revisión de Jefatura. */
    suspend fun enviarRendicionAJefatura(rendicionId: Int) {
        actualizarEstadoRendicion(
            rendicionId = rendicionId,
            nuevoEstado = RendicionEntity.ESTADO_PENDIENTE_JEFATURA
        )
    }

    /** Acción de JEFATURA: Aprueba, Observa o Rechaza una rendición dejando comentario de auditoría. */
    suspend fun resolverRevisionJefatura(
        rendicionId: Int,
        nuevoEstado: String,
        comentarioRevision: String?
    ) {
        actualizarEstadoRendicion(
            rendicionId = rendicionId,
            nuevoEstado = nuevoEstado,
            comentarioRevision = comentarioRevision
        )
    }

    /** Acción de FINANZAS: Registra el código de transferencia/comprobante ERP y cierra la rendición. */
    suspend fun registrarPagoFinanzas(
        rendicionId: Int,
        codigoPagoFinanzas: String
    ) {
        actualizarEstadoRendicion(
            rendicionId = rendicionId,
            nuevoEstado = RendicionEntity.ESTADO_PAGADA_ERP,
            codigoPagoFinanzas = codigoPagoFinanzas
        )
    }

    /** Acción de FINANZAS (Lote ERP): Marca todas las rendiciones aprobadas seleccionadas como PAGADA_ERP. */
    suspend fun procesarPagoLoteFinanzas(
        rendicionIds: List<Int>,
        codigoPagoFinanzas: String
    ) {
        rendicionIds.forEach { id ->
            actualizarEstadoRendicion(
                rendicionId = id,
                nuevoEstado = RendicionEntity.ESTADO_PAGADA_ERP,
                codigoPagoFinanzas = codigoPagoFinanzas
            )
        }
    }

    /**
     * Acción de FINANZAS con API REST: Envía el lote contable al endpoint `POST /finanzas/erp/exportar`
     * (en ngrok o Mock REST) y actualiza el estado en Room.
     */
    suspend fun exportarLoteErpApi(
        rendicionIds: List<Int>,
        codigoPagoErp: String,
        montoTotalClp: Double
    ): ApiResult<ErpExportResponseDto> {
        val idsRemotos = rendicionIds.map { localId ->
            dao.obtenerRendicionPorIdSync(localId)?.let(::extraerIdRemoto) ?: localId
        }
        procesarPagoLoteFinanzas(rendicionIds = rendicionIds, codigoPagoFinanzas = codigoPagoErp)

        val remote = teqGastosRemote
        if (remote != null && (ApiRuntimeConfig.useMockBackend || networkMonitor.isCurrentlyOnline())) {
            return remote.exportarLoteErp(
                ErpExportRequestDto(
                    codigoPagoErp = codigoPagoErp,
                    rendicionIds = idsRemotos,
                    montoTotalClp = montoTotalClp
                )
            )
        }

        return ApiResult.Success(
            data = ErpExportResponseDto(
                loteId = "OFFLINE-CSV-$codigoPagoErp",
                codigoPagoErp = codigoPagoErp,
                cantidadProcesada = rendicionIds.size,
                estadoErp = "EXPORTADO_LOCAL_OFFLINE",
                fechaProcesamiento = "Modo Offline"
            ),
            fromCache = true,
            source = "Exportación Local Room"
        )
    }

    private suspend fun sincronizarEstadoRemoto(
        rendicionId: Int,
        nuevoEstado: String,
        comentarioRevision: String?,
        codigoPagoFinanzas: String?
    ) {
        val remote = teqGastosRemote ?: return
        val rendicionLocal = dao.obtenerRendicionPorIdSync(rendicionId)
        if (!ApiRuntimeConfig.useMockBackend && !networkMonitor.isCurrentlyOnline()) {
            dao.actualizarEstadoSincronizacion(
                rendicionId = rendicionId,
                syncStatus = RendicionEntity.SYNC_PENDIENTE,
                remoteId = rendicionLocal?.remoteId,
                ultimaSincronizacionMillis = System.currentTimeMillis()
            )
            return
        }

        val idRemotoDestino = rendicionLocal?.let(::extraerIdRemoto) ?: rendicionId

        when (
            remote.actualizarEstadoRendicion(
                rendicionId = idRemotoDestino,
                nuevoEstado = nuevoEstado,
                comentarioRevision = comentarioRevision,
                codigoPagoFinanzas = codigoPagoFinanzas
            )
        ) {
            is ApiResult.Success -> {
                dao.actualizarEstadoSincronizacion(
                    rendicionId = rendicionId,
                    syncStatus = RendicionEntity.SYNC_SINCRONIZADO,
                    remoteId = rendicionLocal?.remoteId,
                    ultimaSincronizacionMillis = System.currentTimeMillis()
                )
            }

            is ApiResult.Error -> {
                dao.actualizarEstadoSincronizacion(
                    rendicionId = rendicionId,
                    syncStatus = RendicionEntity.SYNC_PENDIENTE,
                    remoteId = rendicionLocal?.remoteId,
                    ultimaSincronizacionMillis = System.currentTimeMillis()
                )
            }
        }
    }

    // =========================================================================
    // 7. DIAGNÓSTICO Y CONFIGURACIÓN DINÁMICA DE ENDPOINT / NGROK
    // =========================================================================

    suspend fun verificarSaludApi(): ApiResult<ApiHealthDto> {
        val remote = teqGastosRemote
            ?: return ApiResult.Error.NetworkError("Cliente REST corporativo no inicializado.")
        return remote.checkHealth()
    }

    /**
     * Descarga desde `GET /api/v1/catalogos` las listas dinámicas para todos los Combo Boxes
     * (Centros de Costo, Medios de Pago, Categorías + Topes, Monedas y Motivos de Revisión).
     */
    suspend fun sincronizarCatalogosFormulario(): ApiResult<CatalogosFormulario> {
        val remote = teqGastosRemote
        if (remote != null && (ApiRuntimeConfig.useMockBackend || networkMonitor.isCurrentlyOnline())) {
            when (val res = remote.obtenerCatalogos()) {
                is ApiResult.Success -> {
                    val mapeado = RendicionMapper.catalogosDtoToDomain(res.data)
                    _catalogosFormulario.value = mapeado
                    return ApiResult.Success(
                        data = mapeado,
                        fromCache = false,
                        source = mapeado.fuente
                    )
                }

                else -> {
                    return ApiResult.Success(
                        data = _catalogosFormulario.value,
                        fromCache = true,
                        source = _catalogosFormulario.value.fuente
                    )
                }
            }
        }
        return ApiResult.Success(
            data = _catalogosFormulario.value,
            fromCache = true,
            source = _catalogosFormulario.value.fuente
        )
    }

    /**
     * Consulta `GET /api/v1/auth/usuarios` para poblar el Combo Box de perfiles/usuarios en Login desde la API.
     */
    suspend fun obtenerUsuariosCatalogoApi(): ApiResult<List<UsuarioEntity>> {
        val remote = teqGastosRemote
        if (remote != null && (ApiRuntimeConfig.useMockBackend || networkMonitor.isCurrentlyOnline())) {
            when (val res = remote.obtenerUsuarios()) {
                is ApiResult.Success -> {
                    val entidades = res.data.map { dto ->
                        RendicionMapper.usuarioDtoToEntity(dto, passwordLocal = "123456")
                    }
                    if (entidades.isNotEmpty()) {
                        return ApiResult.Success(entidades, fromCache = false, source = "TeqGastos Auth API")
                    }
                }

                else -> Unit
            }
        }
        return ApiResult.Error.NetworkError("Catálogo de usuarios disponible en modo local.")
    }

    fun configurarConexionBackend(url: String, useMock: Boolean): Boolean {
        return if (useMock) {
            ApiRuntimeConfig.setUseMockBackend(true)
            if (url.isNotBlank()) ApiRuntimeConfig.setBackendBaseUrl(url)
            true
        } else {
            ApiRuntimeConfig.configureBackendEndpoint(url = url, disableMockOnSuccess = true)
        }
    }
}
