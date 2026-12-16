package cl.duoc.teqgastos.ui.screens.api

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cl.duoc.teqgastos.data.remote.core.ApiConfig
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeConfig
import cl.duoc.teqgastos.data.repository.TeqGastosRepository
import cl.duoc.teqgastos.domain.model.TasasCambio
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Estado reactivo compartido para configurar y diagnosticar las APIs REST y el túnel **ngrok**
 * desde cualquier pantalla de la app (Login y pestaña Ajustes de los 3 roles).
 */
data class ApiConfigUiState(
    val backendUrlInput: String = ApiRuntimeConfig.backendBaseUrl,
    val backendUrlError: String? = null,
    val backendUrlActiva: String = ApiRuntimeConfig.backendBaseUrl,
    val useMockBackend: Boolean = ApiRuntimeConfig.useMockBackend,
    val isNgrokActivo: Boolean = ApiConfig.isNgrokUrl(ApiRuntimeConfig.backendBaseUrl) && !ApiRuntimeConfig.useMockBackend,
    val isOnline: Boolean = true,
    val hasActiveJwtSession: Boolean = false,
    val tasasCambio: TasasCambio = TasasCambio.DEFAULT_OFFLINE,
    val isTestingHealth: Boolean = false,
    val isSyncing: Boolean = false,
    val isRefreshingRates: Boolean = false,
    val healthStatusOk: Boolean? = null,
    val healthMessage: String? = null,
    val syncMessage: String? = null
)

/**
 * ViewModel centralizado para unificar la configuración de red (túnel **ngrok**, servidor externo o Mock),
 * pruebas de salud `/health`, refresco manual de `mindicador.cl` y sincronización global con Room.
 */
class ApiConfigViewModel(
    private val repository: TeqGastosRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ApiConfigUiState(
            backendUrlInput = repository.apiRuntimeSettings.value.backendBaseUrl,
            backendUrlActiva = repository.apiRuntimeSettings.value.backendBaseUrl,
            useMockBackend = repository.apiRuntimeSettings.value.useMockBackend,
            isNgrokActivo = repository.apiRuntimeSettings.value.isNgrokUrl && !repository.apiRuntimeSettings.value.useMockBackend,
            isOnline = repository.isOnline.value,
            hasActiveJwtSession = repository.hasActiveApiSession.value
        )
    )
    val uiState: StateFlow<ApiConfigUiState> = _uiState.asStateFlow()

    init {
        observarFlujosRepositorio()
    }

    private fun observarFlujosRepositorio() {
        viewModelScope.launch {
            repository.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
        viewModelScope.launch {
            repository.hasActiveApiSession.collect { hasJwt ->
                _uiState.update { it.copy(hasActiveJwtSession = hasJwt) }
            }
        }
        viewModelScope.launch {
            repository.tasasCambio.collect { tasas ->
                _uiState.update { it.copy(tasasCambio = tasas) }
            }
        }
        viewModelScope.launch {
            repository.apiRuntimeSettings.collect { settings ->
                _uiState.update { actual ->
                    actual.copy(
                        backendUrlActiva = settings.backendBaseUrl,
                        useMockBackend = settings.useMockBackend,
                        isNgrokActivo = settings.isNgrokUrl && !settings.useMockBackend
                    )
                }
            }
        }
    }

    fun onBackendUrlInputChange(nuevaUrl: String) {
        val error = validarUrlBackend(nuevaUrl)
        _uiState.update {
            it.copy(
                backendUrlInput = nuevaUrl,
                backendUrlError = error,
                healthMessage = null
            )
        }
    }

    fun onToggleMockMode(useMock: Boolean) {
        val actual = _uiState.value
        val ok = repository.configurarConexionBackend(
            url = actual.backendUrlInput.ifBlank { actual.backendUrlActiva },
            useMock = useMock
        )
        if (!ok && !useMock) {
            _uiState.update {
                it.copy(
                    backendUrlError = "Ingresa una URL válida de ngrok o servidor (ej: https://xxxx.ngrok-free.app/api/v1/)"
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                backendUrlError = null,
                healthStatusOk = null,
                healthMessage = if (useMock) {
                    "Modo Mock REST local activado (autónomo sin servidor externo)."
                } else {
                    "Enrutando todos los ViewModels hacia ${ApiRuntimeConfig.backendBaseUrl}"
                }
            )
        }
    }

    /**
     * Conecta con 1 clic todos los ViewModels al API Gateway local de Spring Boot (`http://10.0.2.2:8080/api/v1/`)
     * desde el emulador de Android Studio y ejecuta la verificación automática de `/health`.
     */
    fun conectarSpringBootLocal() {
        _uiState.update {
            it.copy(
                backendUrlInput = ApiConfig.SPRING_BOOT_EMULATOR_URL,
                backendUrlError = null,
                healthMessage = null
            )
        }
        aplicarUrlNgrokYProbar()
    }

    /**
     * Valida y aplica una URL de túnel **ngrok** (o servidor REST externo), desactiva el modo Mock
     * y ejecuta inmediatamente una prueba de conectividad contra `GET /health`.
     */
    fun aplicarUrlNgrokYProbar() {
        val input = _uiState.value.backendUrlInput.trim()
        val error = validarUrlBackend(input)
        if (error != null) {
            _uiState.update { it.copy(backendUrlError = error) }
            return
        }

        val aplicado = repository.configurarConexionBackend(url = input, useMock = false)
        if (!aplicado) {
            _uiState.update {
                it.copy(backendUrlError = "No se pudo normalizar la URL ingresada.")
            }
            return
        }

        _uiState.update {
            it.copy(
                backendUrlInput = ApiRuntimeConfig.backendBaseUrl,
                backendUrlError = null
            )
        }
        probarConexionApi()
    }

    /**
     * Verifica disponibilidad del backend activo (`GET /health`), ya sea túnel ngrok o Mock REST.
     */
    fun probarConexionApi() {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingHealth = true, healthMessage = null) }
            val inicio = System.currentTimeMillis()
            when (val res = repository.verificarSaludApi()) {
                is ApiResult.Success -> {
                    val latenciaMs = (System.currentTimeMillis() - inicio).coerceAtLeast(1L)
                    val etiquetaDestino = if (_uiState.value.useMockBackend) {
                        "Mock Local REST"
                    } else if (_uiState.value.isNgrokActivo) {
                        "Túnel ngrok"
                    } else {
                        "Backend REST"
                    }
                    _uiState.update {
                        it.copy(
                            isTestingHealth = false,
                            healthStatusOk = true,
                            healthMessage = "Conexión OK ($etiquetaDestino · ${res.data.status} · ${latenciaMs}ms)"
                        )
                    }
                }

                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isTestingHealth = false,
                            healthStatusOk = false,
                            healthMessage = "Error al conectar: ${res.message}"
                        )
                    }
                }
            }
        }
    }

    /**
     * Fuerza actualización de tasas UF y USD desde `https://mindicador.cl/api` y persiste en Room.
     */
    fun actualizarTasasEnVivo() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingRates = true, syncMessage = null) }
            when (val res = repository.sincronizarIndicadoresEconomicos(forzar = true)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isRefreshingRates = false,
                            tasasCambio = res.data,
                            syncMessage = if (!res.fromCache) {
                                "Tasas actualizadas desde mindicador.cl (UF: $${res.data.valorUfClp.toLong()} · USD: $${res.data.valorUsdClp.toLong()})."
                            } else {
                                "Usando respaldo local (${res.source})."
                            }
                        )
                    }
                }

                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isRefreshingRates = false,
                            syncMessage = "No se pudo actualizar tasas: ${res.message}"
                        )
                    }
                }
            }
        }
    }

    /**
     * Sincronización bidireccional completa:
     * 1. Empuja rendiciones `PENDIENTE_SYNC` hacia ngrok/API.
     * 2. Descarga actualizaciones remotas (`GET /rendiciones`) a Room.
     * 3. Actualiza tasas UF/USD desde `mindicador.cl`.
     */
    fun sincronizarTodoConServidor() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, syncMessage = null) }
            val subidas = repository.sincronizarPendientesConServidor()
            val bajadas = repository.descargarRendicionesDesdeServidor()
            repository.sincronizarCatalogosFormulario()
            repository.sincronizarIndicadoresEconomicos(forzar = false)

            val mensaje = when {
                subidas is ApiResult.Success && bajadas is ApiResult.Success ->
                    "Sincronización completa: ${subidas.data} enviada(s) y ${bajadas.data} verificada(s) desde ${subidas.source}."
                subidas is ApiResult.Success ->
                    "Se enviaron ${subidas.data} rendición(es) al servidor."
                subidas is ApiResult.Error ->
                    "Modo Offline-First activo: ${subidas.message}"
                else -> "Sincronización finalizada."
            }

            _uiState.update {
                it.copy(
                    isSyncing = false,
                    syncMessage = mensaje
                )
            }
        }
    }

    private fun validarUrlBackend(url: String): String? {
        val limpia = url.trim()
        if (limpia.isEmpty()) {
            return "Ingresa la URL del túnel ngrok o backend REST"
        }
        val normalizada = ApiRuntimeConfig.normalizarUrlBase(limpia)
            ?: return "La URL debe comenzar con https:// o http:// (ej: https://mi-tunel.ngrok-free.app/api/v1/)"
        if (normalizada.length < 12) {
            return "URL de servidor demasiado corta"
        }
        return null
    }
}

class ApiConfigViewModelFactory(
    private val repository: TeqGastosRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ApiConfigViewModel::class.java)) {
            return ApiConfigViewModel(repository) as T
        }
        throw IllegalArgumentException("Clase ViewModel desconocida: ${modelClass.name}")
    }
}
