package cl.duoc.teqgastos.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cl.duoc.teqgastos.data.local.entities.UsuarioEntity
import cl.duoc.teqgastos.data.remote.core.ApiConfig
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeConfig
import cl.duoc.teqgastos.data.repository.TeqGastosRepository
import cl.duoc.teqgastos.domain.validators.AuthValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Perfiles de prueba para inicio de sesión rápido por rol.
 */
enum class PerfilDemo(
    val tituloBoton: String,
    val email: String,
    val password: String,
    val rol: String,
    val subtitulo: String
) {
    TECNICO(
        tituloBoton = "Demo Técnico",
        email = "tecnico@teqmed.cl",
        password = "123456",
        rol = UsuarioEntity.ROL_TECNICO,
        subtitulo = "Carlos Muñoz · Terreno"
    ),
    JEFATURA(
        tituloBoton = "Demo Jefatura",
        email = "jefatura@teqmed.cl",
        password = "123456",
        rol = UsuarioEntity.ROL_JEFATURA,
        subtitulo = "Andrea Soto · Aprobador"
    ),
    FINANZAS(
        tituloBoton = "Demo Finanzas",
        email = "finanzas@teqmed.cl",
        password = "123456",
        rol = UsuarioEntity.ROL_FINANZAS,
        subtitulo = "Roberto Gómez · ERP"
    )
}

/**
 * Estado de la pantalla de inicio de sesión, incluyendo estado de conectividad y sesión API/ngrok.
 */
data class LoginUiState(
    val email: String = "",
    val emailError: String? = null,
    val password: String = "",
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val authError: String? = null,
    val usuarioAutenticado: UsuarioEntity? = null,
    val perfilDemoActivo: PerfilDemo? = null,
    val sesionApiActiva: Boolean = false,
    val origenAutenticacion: String? = null,
    val isOnline: Boolean = true,
    val modoMockActivo: Boolean = ApiRuntimeConfig.useMockBackend,
    val backendUrlActiva: String = ApiRuntimeConfig.backendBaseUrl,
    val usuariosCatalogoApi: List<UsuarioEntity> = emptyList(),
    val usuariosCargadosDesdeApi: Boolean = false
) {
    val esFormularioValido: Boolean
        get() = email.isNotBlank() &&
            password.isNotBlank() &&
            emailError == null &&
            passwordError == null
}

/**
 * ViewModel encargado del inicio de sesión híbrido (API REST JWT / ngrok + respaldo Room Offline-First).
 */
class AuthViewModel(
    private val repository: TeqGastosRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LoginUiState(
            isOnline = repository.isOnline.value,
            modoMockActivo = repository.apiRuntimeSettings.value.useMockBackend,
            backendUrlActiva = repository.apiRuntimeSettings.value.backendBaseUrl
        )
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
        viewModelScope.launch {
            repository.apiRuntimeSettings.collect { settings ->
                _uiState.update {
                    it.copy(
                        modoMockActivo = settings.useMockBackend,
                        backendUrlActiva = settings.backendBaseUrl
                    )
                }
                cargarUsuariosDesdeApi()
            }
        }
    }

    fun cargarUsuariosDesdeApi() {
        viewModelScope.launch {
            repository.sincronizarCatalogosFormulario()
            when (val res = repository.obtenerUsuariosCatalogoApi()) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            usuariosCatalogoApi = res.data,
                            usuariosCargadosDesdeApi = true
                        )
                    }
                }

                is ApiResult.Error -> {
                    if (_uiState.value.usuariosCatalogoApi.isEmpty()) {
                        val fallback = PerfilDemo.entries.mapIndexed { idx, p ->
                            UsuarioEntity(
                                id = idx + 1,
                                nombre = p.subtitulo,
                                email = p.email,
                                password = p.password,
                                rol = p.rol,
                                centroCostoAutorizado = "CC-104"
                            )
                        }
                        _uiState.update {
                            it.copy(
                                usuariosCatalogoApi = fallback,
                                usuariosCargadosDesdeApi = false
                            )
                        }
                    }
                }
            }
        }
    }

    fun seleccionarUsuarioCatalogo(usuario: UsuarioEntity) {
        val perfil = PerfilDemo.entries.find {
            it.email.equals(usuario.email.trim(), ignoreCase = true) ||
                it.rol.equals(usuario.rol.trim(), ignoreCase = true)
        }
        val pwd = usuario.password.ifBlank { "123456" }
        _uiState.update {
            it.copy(
                email = usuario.email,
                emailError = AuthValidator.validarEmail(usuario.email),
                password = pwd,
                passwordError = AuthValidator.validarPassword(pwd),
                authError = null,
                perfilDemoActivo = perfil
            )
        }
    }

    /**
     * Actualiza el correo electrónico y ejecuta validación en tiempo real desde el dominio.
     */
    fun onEmailChange(nuevoEmail: String) {
        val error = AuthValidator.validarEmail(nuevoEmail)
        _uiState.update { estadoActual ->
            estadoActual.copy(
                email = nuevoEmail,
                emailError = error,
                authError = null,
                perfilDemoActivo = PerfilDemo.entries.find {
                    it.email.equals(nuevoEmail.trim(), ignoreCase = true)
                }
            )
        }
    }

    /**
     * Actualiza la contraseña y ejecuta validación en tiempo real desde el dominio.
     */
    fun onPasswordChange(nuevaPassword: String) {
        val error = AuthValidator.validarPassword(nuevaPassword)
        _uiState.update { estadoActual ->
            estadoActual.copy(
                password = nuevaPassword,
                passwordError = error,
                authError = null
            )
        }
    }

    /**
     * Carga instantáneamente las credenciales de demostración por rol corporativo
     * ("Demo Técnico", "Demo Jefatura", "Demo Finanzas").
     */
    fun seleccionarCredencialesDemo(
        perfil: PerfilDemo,
        autoIniciarSesion: Boolean = false
    ) {
        val emailError = AuthValidator.validarEmail(perfil.email)
        val passwordError = AuthValidator.validarPassword(perfil.password)

        _uiState.update { estadoActual ->
            estadoActual.copy(
                email = perfil.email,
                emailError = emailError,
                password = perfil.password,
                passwordError = passwordError,
                authError = null,
                perfilDemoActivo = perfil
            )
        }

        if (autoIniciarSesion) {
            iniciarSesion()
        }
    }

    /**
     * Valida el formulario completo y autentica vía API REST (`POST /auth/login` en ngrok o Mock)
     * con fallback transparente a Room SQLite si el dispositivo opera sin red.
     */
    fun iniciarSesion() {
        val estadoActual = _uiState.value
        val errorEmail = AuthValidator.validarEmail(estadoActual.email)
        val errorPassword = AuthValidator.validarPassword(estadoActual.password)

        if (errorEmail != null || errorPassword != null) {
            _uiState.update {
                it.copy(
                    emailError = errorEmail,
                    passwordError = errorPassword,
                    authError = "Por favor corrija los campos marcados en rojo antes de continuar."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null) }
            try {
                val usuario = repository.login(
                    email = estadoActual.email.trim(),
                    password = estadoActual.password
                )
                if (usuario != null) {
                    val tieneJwt = repository.hasActiveApiSession.value
                    val settings = repository.apiRuntimeSettings.value
                    val origen = when {
                        tieneJwt && !settings.useMockBackend && ApiConfig.isNgrokUrl(settings.backendBaseUrl) ->
                            "API ngrok (JWT)"
                        tieneJwt && !settings.useMockBackend ->
                            "API REST Externa (JWT)"
                        tieneJwt ->
                            "API REST Mock (JWT)"
                        else ->
                            "Room Offline-First"
                    }

                    // Precarga en segundo plano de tasas UF/USD (mindicador.cl) y datos del servidor
                    launch {
                        repository.sincronizarIndicadoresEconomicos(forzar = false)
                        if (!settings.useMockBackend) {
                            repository.descargarRendicionesDesdeServidor(rol = usuario.rol)
                        }
                    }

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            usuarioAutenticado = usuario,
                            sesionApiActiva = tieneJwt,
                            origenAutenticacion = origen,
                            authError = null
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            authError = "Credenciales incorrectas. Verifique su correo y contraseña o seleccione un perfil Demo."
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        authError = "Error al autenticar: ${e.localizedMessage ?: "Error desconocido"}"
                    )
                }
            }
        }
    }

    fun limpiarErrorAutenticacion() {
        _uiState.update { it.copy(authError = null) }
    }

    /**
     * Cierra la sesión activa, revoca el token JWT en memoria y restablece el formulario de login.
     */
    fun cerrarSesion() {
        repository.cerrarSesionRemota()
        _uiState.value = LoginUiState(
            isOnline = repository.isOnline.value,
            modoMockActivo = repository.apiRuntimeSettings.value.useMockBackend,
            backendUrlActiva = repository.apiRuntimeSettings.value.backendBaseUrl
        )
    }
}

/**
 * Factory para inyectar `TeqGastosRepository` en `AuthViewModel` sin requerir frameworks externos.
 */
class AuthViewModelFactory(
    private val repository: TeqGastosRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            return AuthViewModel(repository) as T
        }
        throw IllegalArgumentException("Clase ViewModel desconocida: ${modelClass.name}")
    }
}
