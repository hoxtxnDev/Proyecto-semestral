package cl.duoc.teqgastos.ui.screens.tecnico

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cl.duoc.teqgastos.data.local.entities.GastoEntity
import cl.duoc.teqgastos.data.local.entities.RendicionEntity
import cl.duoc.teqgastos.data.local.entities.UsuarioEntity
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeConfig
import cl.duoc.teqgastos.data.repository.TeqGastosRepository
import cl.duoc.teqgastos.domain.model.CatalogosFormulario
import cl.duoc.teqgastos.domain.model.OpcionCatalogoUi
import cl.duoc.teqgastos.domain.model.TasasCambio
import cl.duoc.teqgastos.domain.validators.GastoValidator
import cl.duoc.teqgastos.utils.NativeResourcesHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Categorías de gasto disponibles para registro en terreno.
 */
enum class CategoriaGastoUi(
    val codigo: String,
    val nombreVisible: String,
    val topeEtiqueta: String
) {
    ALIMENTACION(GastoEntity.CAT_ALIMENTACION, "Alimentación", "$15.000/día"),
    ALOJAMIENTO(GastoEntity.CAT_ALOJAMIENTO, "Alojamiento", "$65.000/noche"),
    COMBUSTIBLE(GastoEntity.CAT_COMBUSTIBLE, "Combustible", "$60.000/carga"),
    PEAJE_ESTAC(GastoEntity.CAT_PEAJE_ESTACIONAMIENTO, "Peaje / Estac.", "$25.000/evento"),
    INSUMOS(GastoEntity.CAT_INSUMOS, "Insumos", "$50.000/compra")
}

/**
 * Estado de interfaz para la bandeja de rendiciones y el formulario de gasto del técnico.
 * Incorpora tasas UF/USD dinámicas (`mindicador.cl`), dirección GPS (Nominatim) y estado de sincronización API/ngrok.
 */
data class TecnicoUiState(
    val nombreTecnicoActivo: String = "Carlos Muñoz",
    val emailTecnicoActivo: String = "tecnico@teqmed.cl",
    val inicialesTecnico: String = "CM",
    val rendicionSeleccionadaId: Int? = null,
    val centroCostoActivo: String = "CC-104 · Operaciones Concepción",
    val medioPagoActivo: String = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
    val mostrarSoloEditables: Boolean = false,
    val mostrarDialogoNuevaRendicion: Boolean = false,
    val rendicionEditandoId: Int? = null,
    val nuevoCentroCostoInput: String = "CC-104 · Operaciones Concepción",
    val nuevoCentroCostoError: String? = null,
    val nuevoMedioPagoInput: String = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
    val rutProveedor: String = "",
    val rutError: String? = null,
    val folioBoleta: String = "",
    val folioError: String? = null,
    val montoTexto: String = "",
    val montoError: String? = null,
    val moneda: String = GastoEntity.MONEDA_CLP,
    val categoriaSeleccionada: CategoriaGastoUi = CategoriaGastoUi.ALIMENTACION,
    val categoriaCodigo: String = GastoEntity.CAT_ALIMENTACION,
    val catalogos: CatalogosFormulario = CatalogosFormulario.DEFAULT_OFFLINE,
    val fechaGastoMillis: Long = System.currentTimeMillis(),
    val fechaError: String? = null,
    val fotoUri: String? = null,
    val fotoError: String? = null,
    val latitud: Double = NativeResourcesHelper.DEFAULT_LAT_CONCEPCION,
    val longitud: Double = NativeResourcesHelper.DEFAULT_LON_CONCEPCION,
    val direccionGps: String? = null,
    val cargandoDireccionGps: Boolean = false,
    val ubicacionCapturada: Boolean = false,
    val capturandoGps: Boolean = false,
    val tasaUfClp: Double = GastoValidator.TASA_UF_CLP_DEFAULT,
    val tasaUsdClp: Double = GastoValidator.TASA_USD_CLP_DEFAULT,
    val fechaTasas: String = TasasCambio.DEFAULT_OFFLINE.fechaIndicadores,
    val fuenteTasas: String = TasasCambio.DEFAULT_OFFLINE.fuente,
    val tasasEnVivo: Boolean = false,
    val cargandoTasas: Boolean = false,
    val isOnline: Boolean = true,
    val sincronizandoApi: Boolean = false,
    val searchQuery: String = "",
    val tabActiva: String = "Inicio",
    val isSubmitting: Boolean = false,
    val mensajeExito: String? = null,
    val mensajeErrorGeneral: String? = null
) {
    val montoOriginalNumerico: Double
        get() = montoTexto.trim().replace(",", ".").toDoubleOrNull() ?: 0.0

    val montoConvertidoClp: Double
        get() = GastoValidator.convertirAClp(
            montoOriginal = montoOriginalNumerico,
            moneda = moneda,
            tasaUfClp = tasaUfClp,
            tasaUsdClp = tasaUsdClp
        )

    val opcionCategoriaActiva: OpcionCatalogoUi
        get() = catalogos.buscarCategoria(categoriaCodigo)
            ?: OpcionCatalogoUi(
                tipo = "CATEGORIA_GASTO",
                codigo = categoriaSeleccionada.codigo,
                etiqueta = categoriaSeleccionada.nombreVisible,
                topeMaximoClp = GastoValidator.obtenerTopeCategoriaClp(categoriaSeleccionada.codigo),
                subtitulo = categoriaSeleccionada.topeEtiqueta
            )

    val topeCategoriaActivaClp: Double
        get() = opcionCategoriaActiva.topeMaximoClp
            ?: GastoValidator.obtenerTopeCategoriaClp(categoriaCodigo)
            ?: GastoValidator.TOPE_ALIMENTACION_CLP
}

/**
 * ViewModel para el flujo de Técnico en Terreno (`TecnicoHomeScreen` y `FormularioGastoScreen`).
 * Integrado con:
 * - `mindicador.cl` (UF/USD en vivo + caché Room)
 * - `OpenStreetMap Nominatim` (geocodificación inversa GPS -> dirección legible)
 * - API REST corporativa / **ngrok** (TeqRuta, creación y sincronización Offline-First de rendiciones)
 */
class TecnicoViewModel(
    private val repository: TeqGastosRepository,
    tecnicoId: Int,
    nombreTecnico: String
) : ViewModel() {

    private var activeTecnicoId: Int = tecnicoId
    private var activeNombreTecnico: String = nombreTecnico

    val centrosCostoDisponibles: List<String>
        get() = _uiState.value.catalogos.centrosCosto.map { it.codigo }

    val mediosPagoDisponibles: List<Pair<String, String>>
        get() = _uiState.value.catalogos.mediosPago.map { it.codigo to it.etiqueta }

    private val _uiState = MutableStateFlow(
        TecnicoUiState(
            nombreTecnicoActivo = nombreTecnico,
            inicialesTecnico = calcularIniciales(nombreTecnico),
            isOnline = repository.isOnline.value,
            catalogos = repository.catalogosFormulario.value
        )
    )
    val uiState: StateFlow<TecnicoUiState> = _uiState.asStateFlow()

    /** Flujo reactivo de tasas UF/USD observado desde Room (sincronizado con `mindicador.cl`). */
    val tasasCambio: StateFlow<TasasCambio> = repository.tasasCambio.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TasasCambio.DEFAULT_OFFLINE
    )

    /** Lista reactiva de rendiciones en Room. */
    val misRendiciones: StateFlow<List<RendicionEntity>> = repository
        .obtenerTodasLasRendiciones()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    /** Mapa reactivo `rendicionId -> List<GastoEntity>` para expandir tarjetas con `animateContentSize`. */
    val gastosPorRendicion: StateFlow<Map<Int, List<GastoEntity>>> = repository
        .obtenerTodosLosGastos()
        .map { lista -> lista.groupBy { it.rendicionId } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    init {
        viewModelScope.launch {
            repository.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
        viewModelScope.launch {
            repository.tasasCambio.collect { tasas ->
                aplicarTasasAlEstado(tasas)
            }
        }
        viewModelScope.launch {
            repository.catalogosFormulario.collect { catalogos ->
                _uiState.update { actual ->
                    val topeOverride = catalogos.obtenerTopeCategoriaClp(actual.categoriaCodigo)
                    val errorRecalc = if (actual.montoTexto.isNotBlank()) {
                        GastoValidator.validarMontoTextoSegunCategoria(
                            montoTexto = actual.montoTexto,
                            categoria = actual.categoriaCodigo,
                            moneda = actual.moneda,
                            tasaUfClp = actual.tasaUfClp,
                            tasaUsdClp = actual.tasaUsdClp,
                            topeOverrideClp = topeOverride
                        )
                    } else {
                        actual.montoError
                    }
                    actual.copy(catalogos = catalogos, montoError = errorRecalc)
                }
            }
        }
        viewModelScope.launch {
            repository.sincronizarCatalogosFormulario()
            if (!ApiRuntimeConfig.useMockBackend) {
                repository.descargarRendicionesDesdeServidor(rol = UsuarioEntity.ROL_TECNICO)
            }
        }
        actualizarTasasCambio(forzar = false)
    }

    /**
     * Actualiza el técnico activo cuando inicia sesión un usuario desde `AuthViewModel` / `AppNavGraph`.
     */
    fun configurarTecnicoActivo(
        tecnicoId: Int,
        nombreTecnico: String,
        email: String = "tecnico@teqmed.cl",
        centroCostoAutorizado: String? = null
    ) {
        val nombreLimpio = nombreTecnico.trim().ifEmpty { "Carlos Muñoz" }
        activeTecnicoId = tecnicoId
        activeNombreTecnico = nombreLimpio
        _uiState.update { actual ->
            actual.copy(
                nombreTecnicoActivo = nombreLimpio,
                emailTecnicoActivo = email.trim().ifEmpty { actual.emailTecnicoActivo },
                inicialesTecnico = calcularIniciales(nombreLimpio),
                centroCostoActivo = centroCostoAutorizado?.trim()?.takeIf { it.isNotEmpty() }
                    ?: actual.centroCostoActivo
            )
        }
        viewModelScope.launch {
            repository.sincronizarCatalogosFormulario()
            if (!ApiRuntimeConfig.useMockBackend) {
                repository.descargarRendicionesDesdeServidor(rol = UsuarioEntity.ROL_TECNICO)
            }
        }
    }

    fun alternarFiltroEditables() {
        _uiState.update { it.copy(mostrarSoloEditables = !it.mostrarSoloEditables) }
    }

    fun limpiarMensajesFeedback() {
        _uiState.update { it.copy(mensajeExito = null, mensajeErrorGeneral = null) }
    }

    private companion object {
        fun calcularIniciales(nombre: String): String {
            return nombre.trim()
                .split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.take(1).uppercase() }
                .ifEmpty { "CM" }
        }
    }

    private fun aplicarTasasAlEstado(tasas: TasasCambio) {
        _uiState.update { actual ->
            val errorMontoRecalculado = if (actual.montoTexto.isNotBlank()) {
                GastoValidator.validarMontoTextoSegunCategoria(
                    montoTexto = actual.montoTexto,
                    categoria = actual.categoriaCodigo,
                    moneda = actual.moneda,
                    tasaUfClp = tasas.valorUfClp,
                    tasaUsdClp = tasas.valorUsdClp,
                    topeOverrideClp = actual.catalogos.obtenerTopeCategoriaClp(actual.categoriaCodigo)
                )
            } else {
                actual.montoError
            }
            actual.copy(
                tasaUfClp = tasas.valorUfClp,
                tasaUsdClp = tasas.valorUsdClp,
                fechaTasas = tasas.fechaIndicadores,
                fuenteTasas = tasas.fuente,
                tasasEnVivo = tasas.esEnVivo,
                montoError = errorMontoRecalculado
            )
        }
    }

    /**
     * Consulta la API pública `mindicador.cl` para actualizar UF y USD en vivo y guarda caché en Room.
     */
    fun actualizarTasasCambio(forzar: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(cargandoTasas = true) }
            when (val res = repository.sincronizarIndicadoresEconomicos(forzar = forzar)) {
                is ApiResult.Success -> {
                    aplicarTasasAlEstado(res.data)
                    _uiState.update { it.copy(cargandoTasas = false) }
                }

                is ApiResult.Error -> {
                    _uiState.update { it.copy(cargandoTasas = false) }
                }
            }
        }
    }

    /**
     * Sincroniza rendiciones pendientes hacia la API REST / **ngrok** y descarga novedades del servidor.
     */
    fun sincronizarConServidor() {
        viewModelScope.launch {
            _uiState.update { it.copy(sincronizandoApi = true, mensajeErrorGeneral = null) }
            repository.sincronizarCatalogosFormulario()
            val subidas = repository.sincronizarPendientesConServidor()
            val bajadas = repository.descargarRendicionesDesdeServidor(rol = UsuarioEntity.ROL_TECNICO)
            repository.sincronizarIndicadoresEconomicos(forzar = false)

            when (subidas) {
                is ApiResult.Success -> {
                    val descargadas = (bajadas as? ApiResult.Success)?.data ?: 0
                    _uiState.update {
                        it.copy(
                            sincronizandoApi = false,
                            mensajeExito = "Sincronización API completa (${subidas.source}): ${subidas.data} enviada(s), $descargadas consultada(s)."
                        )
                    }
                }

                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            sincronizandoApi = false,
                            mensajeErrorGeneral = subidas.message
                        )
                    }
                }
            }
        }
    }

    // =========================================================================
    // 1. GESTIÓN DE RENDICIONES Y TRASLADO TEQRUTA (TecnicoHomeScreen)
    // =========================================================================

    fun abrirDialogoNuevaRendicion() {
        _uiState.update {
            it.copy(
                mostrarDialogoNuevaRendicion = true,
                rendicionEditandoId = null,
                nuevoCentroCostoInput = it.centroCostoActivo,
                nuevoCentroCostoError = null,
                nuevoMedioPagoInput = it.medioPagoActivo
            )
        }
    }

    fun abrirDialogoEditarRendicion(rendicion: RendicionEntity) {
        _uiState.update {
            it.copy(
                mostrarDialogoNuevaRendicion = true,
                rendicionEditandoId = rendicion.id,
                nuevoCentroCostoInput = rendicion.centroCosto,
                nuevoCentroCostoError = null,
                nuevoMedioPagoInput = rendicion.medioPago
            )
        }
    }

    fun cerrarDialogoNuevaRendicion() {
        _uiState.update {
            it.copy(
                mostrarDialogoNuevaRendicion = false,
                rendicionEditandoId = null,
                nuevoCentroCostoError = null
            )
        }
    }

    fun onNuevoCentroCostoChange(valor: String) {
        _uiState.update {
            it.copy(
                nuevoCentroCostoInput = valor,
                nuevoCentroCostoError = GastoValidator.validarCentroCosto(valor)
            )
        }
    }

    fun onNuevoMedioPagoChange(medioPago: String) {
        _uiState.update { it.copy(nuevoMedioPagoInput = medioPago) }
    }

    /**
     * Crea una nueva carpeta de rendición en estado `BORRADOR` en Room y la sincroniza con la API REST / ngrok.
     */
    fun crearNuevaRendicion(onCreated: (Int) -> Unit = {}) {
        val actual = _uiState.value
        val errorCc = GastoValidator.validarCentroCosto(actual.nuevoCentroCostoInput)
        if (errorCc != null) {
            _uiState.update { it.copy(nuevoCentroCostoError = errorCc) }
            return
        }

        viewModelScope.launch {
            val nuevoId = repository.crearRendicion(
                RendicionEntity(
                    tecnicoId = activeTecnicoId,
                    nombreTecnico = activeNombreTecnico,
                    centroCosto = actual.nuevoCentroCostoInput.trim(),
                    medioPago = actual.nuevoMedioPagoInput,
                    fechaCreacion = System.currentTimeMillis(),
                    montoTotalClp = 0.0,
                    estado = RendicionEntity.ESTADO_BORRADOR
                )
            ).toInt()

            _uiState.update {
                it.copy(
                    mostrarDialogoNuevaRendicion = false,
                    rendicionSeleccionadaId = nuevoId,
                    centroCostoActivo = actual.nuevoCentroCostoInput.trim(),
                    medioPagoActivo = actual.nuevoMedioPagoInput,
                    mensajeExito = "Nueva rendición #$nuevoId creada (${actual.nuevoCentroCostoInput.trim()}).",
                    mensajeErrorGeneral = null
                )
            }
            onCreated(nuevoId)
        }
    }

    /**
     * Operación UPDATE de CRUD: guarda los cambios de Centro de Costo y Medio de Pago
     * en Room y en `PUT /rendiciones/{id}` del microservicio Spring Boot / ngrok / Mock.
     */
    fun guardarEdicionRendicion() {
        val actual = _uiState.value
        val idEditar = actual.rendicionEditandoId ?: return
        val errorCc = GastoValidator.validarCentroCosto(actual.nuevoCentroCostoInput)
        if (errorCc != null) {
            _uiState.update { it.copy(nuevoCentroCostoError = errorCc) }
            return
        }

        viewModelScope.launch {
            repository.actualizarDatosRendicion(
                rendicionId = idEditar,
                nuevoCentroCosto = actual.nuevoCentroCostoInput.trim(),
                nuevoMedioPago = actual.nuevoMedioPagoInput
            )
            _uiState.update {
                it.copy(
                    mostrarDialogoNuevaRendicion = false,
                    rendicionEditandoId = null,
                    centroCostoActivo = actual.nuevoCentroCostoInput.trim(),
                    medioPagoActivo = actual.nuevoMedioPagoInput,
                    mensajeExito = "Rendición #$idEditar actualizada (${actual.nuevoCentroCostoInput.trim()}).",
                    mensajeErrorGeneral = null
                )
            }
        }
    }

    /**
     * Operación DELETE de CRUD: elimina una carpeta de rendición editable en Room
     * y en `DELETE /rendiciones/{id}` del microservicio remoto.
     */
    fun eliminarRendicion(rendicionId: Int) {
        viewModelScope.launch {
            repository.eliminarRendicionCompleta(rendicionId)
            _uiState.update { actual ->
                actual.copy(
                    rendicionSeleccionadaId = if (actual.rendicionSeleccionadaId == rendicionId) null else actual.rendicionSeleccionadaId,
                    mensajeExito = "Rendición #$rendicionId eliminada correctamente.",
                    mensajeErrorGeneral = null
                )
            }
        }
    }

    /**
     * Importa el último traslado desde la API de **TeqRuta** (`GET /teqruta/traslados/ultimo`)
     * con fallback offline seguro a Concepción (Peaje `$4.800` + Combustible `$22.500`).
     */
    fun importarTrasladoTeqRuta(rendicionIdDestino: Int? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, mensajeErrorGeneral = null, mensajeExito = null) }

            val ahora = System.currentTimeMillis()
            val rendicionId = rendicionIdDestino
                ?: misRendiciones.value.firstOrNull { it.estado == RendicionEntity.ESTADO_BORRADOR }?.id
                ?: repository.crearRendicion(
                    RendicionEntity(
                        tecnicoId = activeTecnicoId,
                        nombreTecnico = activeNombreTecnico,
                        centroCosto = _uiState.value.centroCostoActivo,
                        medioPago = _uiState.value.medioPagoActivo,
                        fechaCreacion = ahora,
                        montoTotalClp = 0.0,
                        estado = RendicionEntity.ESTADO_BORRADOR
                    )
                ).toInt()

            when (val res = repository.importarTrasladoTeqRutaApi(activeTecnicoId, rendicionId)) {
                is ApiResult.Success -> {
                    val totalImportado = res.data.sumOf { it.montoConvertidoClp }
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            rendicionSeleccionadaId = rendicionId,
                            mensajeExito = "Traslado TeqRuta importado (${res.source}) en Rendición #$rendicionId por ${GastoValidator.formatearClp(totalImportado)} CLP."
                        )
                    }
                }

                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            mensajeErrorGeneral = res.message
                        )
                    }
                }
            }
        }
    }

    /**
     * Envía una rendición en estado BORRADOR u OBSERVADA a evaluación de Jefatura (`PENDIENTE_JEFATURA`).
     */
    fun enviarRendicionAJefatura(rendicionId: Int) {
        viewModelScope.launch {
            repository.enviarRendicionAJefatura(rendicionId)
            _uiState.update {
                it.copy(
                    mensajeExito = "Rendición #$rendicionId enviada exitosamente a evaluación de Jefatura.",
                    mensajeErrorGeneral = null
                )
            }
        }
    }

    fun eliminarGastoDeRendicion(gastoId: Int, rendicionId: Int) {
        viewModelScope.launch {
            repository.eliminarGasto(gastoId, rendicionId)
            _uiState.update {
                it.copy(mensajeExito = "Gasto eliminado y monto total actualizado.")
            }
        }
    }

    // =========================================================================
    // 2. FORMULARIO DE GASTO CON CÁMARA, GPS + NOMINATIM Y TASAS EN VIVO
    // =========================================================================

    fun prepararFormularioParaRendicion(rendicionId: Int?) {
        val rendicion = misRendiciones.value.find { it.id == rendicionId }
        _uiState.update { actual ->
            actual.copy(
                rendicionSeleccionadaId = rendicionId,
                centroCostoActivo = rendicion?.centroCosto ?: actual.centroCostoActivo,
                medioPagoActivo = rendicion?.medioPago ?: actual.medioPagoActivo,
                rutProveedor = "",
                rutError = null,
                folioBoleta = "",
                folioError = null,
                montoTexto = "",
                montoError = null,
                moneda = GastoEntity.MONEDA_CLP,
                categoriaSeleccionada = CategoriaGastoUi.ALIMENTACION,
                categoriaCodigo = GastoEntity.CAT_ALIMENTACION,
                fechaGastoMillis = System.currentTimeMillis(),
                fechaError = null,
                fotoUri = null,
                fotoError = null,
                latitud = NativeResourcesHelper.DEFAULT_LAT_CONCEPCION,
                longitud = NativeResourcesHelper.DEFAULT_LON_CONCEPCION,
                direccionGps = null,
                cargandoDireccionGps = false,
                ubicacionCapturada = false,
                tabActiva = "Inicio",
                mensajeExito = null,
                mensajeErrorGeneral = null
            )
        }
    }

    fun alternarCentroCosto() {
        _uiState.update { actual ->
            val lista = centrosCostoDisponibles.ifEmpty { listOf(actual.centroCostoActivo) }
            val idx = lista.indexOf(actual.centroCostoActivo)
            val siguiente = lista[(idx + 1) % lista.size]
            actual.copy(centroCostoActivo = siguiente)
        }
    }

    fun onCentroCostoActivoChange(nuevoCentroCosto: String) {
        _uiState.update { it.copy(centroCostoActivo = nuevoCentroCosto) }
    }

    fun onRutChange(nuevoRut: String) {
        val error = GastoValidator.validarRutProveedor(nuevoRut)
        _uiState.update {
            it.copy(
                rutProveedor = nuevoRut,
                rutError = error,
                mensajeErrorGeneral = null,
                mensajeExito = null
            )
        }
    }

    fun onFolioChange(nuevoFolio: String) {
        val error = GastoValidator.validarFolioBoleta(nuevoFolio)
        _uiState.update {
            it.copy(
                folioBoleta = nuevoFolio,
                folioError = error,
                mensajeErrorGeneral = null,
                mensajeExito = null
            )
        }
    }

    fun onMontoChange(nuevoMonto: String) {
        val actual = _uiState.value
        val error = GastoValidator.validarMontoTextoSegunCategoria(
            montoTexto = nuevoMonto,
            categoria = actual.categoriaCodigo,
            moneda = actual.moneda,
            tasaUfClp = actual.tasaUfClp,
            tasaUsdClp = actual.tasaUsdClp,
            topeOverrideClp = actual.catalogos.obtenerTopeCategoriaClp(actual.categoriaCodigo)
        )
        _uiState.update {
            it.copy(
                montoTexto = nuevoMonto,
                montoError = error,
                mensajeErrorGeneral = null,
                mensajeExito = null
            )
        }
    }

    fun onMonedaChange(nuevaMoneda: String) {
        val actual = _uiState.value
        val errorMonto = if (actual.montoTexto.isNotBlank()) {
            GastoValidator.validarMontoTextoSegunCategoria(
                montoTexto = actual.montoTexto,
                categoria = actual.categoriaCodigo,
                moneda = nuevaMoneda,
                tasaUfClp = actual.tasaUfClp,
                tasaUsdClp = actual.tasaUsdClp,
                topeOverrideClp = actual.catalogos.obtenerTopeCategoriaClp(actual.categoriaCodigo)
            )
        } else {
            null
        }
        _uiState.update {
            it.copy(
                moneda = nuevaMoneda,
                montoError = errorMonto,
                mensajeErrorGeneral = null
            )
        }
    }

    fun onCategoriaChange(nuevaCategoria: CategoriaGastoUi) {
        onCategoriaCodigoChange(nuevaCategoria.codigo)
    }

    fun onCategoriaCodigoChange(nuevoCodigo: String) {
        val actual = _uiState.value
        val enumEquivalente = CategoriaGastoUi.entries.firstOrNull {
            it.codigo.equals(nuevoCodigo.trim(), ignoreCase = true)
        } ?: actual.categoriaSeleccionada
        val errorMonto = if (actual.montoTexto.isNotBlank()) {
            GastoValidator.validarMontoTextoSegunCategoria(
                montoTexto = actual.montoTexto,
                categoria = nuevoCodigo,
                moneda = actual.moneda,
                tasaUfClp = actual.tasaUfClp,
                tasaUsdClp = actual.tasaUsdClp,
                topeOverrideClp = actual.catalogos.obtenerTopeCategoriaClp(nuevoCodigo)
            )
        } else {
            null
        }
        _uiState.update {
            it.copy(
                categoriaSeleccionada = enumEquivalente,
                categoriaCodigo = nuevoCodigo,
                montoError = errorMonto,
                mensajeErrorGeneral = null
            )
        }
    }

    fun onFechaChange(nuevaFechaMillis: Long) {
        val errorFecha = GastoValidator.validarFechaGasto(nuevaFechaMillis)
        _uiState.update {
            it.copy(
                fechaGastoMillis = nuevaFechaMillis,
                fechaError = errorFecha,
                mensajeErrorGeneral = null
            )
        }
    }

    fun onFotoCapturada(uriString: String?) {
        _uiState.update {
            it.copy(
                fotoUri = uriString,
                fotoError = GastoValidator.validarFotoComprobante(uriString),
                mensajeErrorGeneral = null
            )
        }
    }

    fun onToggleFotoComprobante(uriPersonalizada: String? = null) {
        _uiState.update { actual ->
            val nuevaUri = when {
                uriPersonalizada != null -> uriPersonalizada
                actual.fotoUri == null -> "content://cl.duoc.teqgastos.fileprovider/boletas_cache/IMG_3841.jpg"
                else -> null
            }
            actual.copy(
                fotoUri = nuevaUri,
                fotoError = GastoValidator.validarFotoComprobante(nuevaUri),
                mensajeErrorGeneral = null
            )
        }
    }

    /**
     * Captura coordenadas GPS reales y luego consulta la API pública de OpenStreetMap Nominatim
     * para resolver automáticamente la dirección legible de calle/comuna.
     */
    fun capturarUbicacionGps(context: Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(capturandoGps = true) }
            val (lat, lon) = NativeResourcesHelper.obtenerUbicacionActual(context)
            _uiState.update {
                it.copy(
                    latitud = lat,
                    longitud = lon,
                    ubicacionCapturada = true,
                    capturandoGps = false
                )
            }
            resolverDireccionDesdeGps(lat, lon)
        }
    }

    fun onActualizarUbicacion(lat: Double, lon: Double) {
        _uiState.update {
            it.copy(latitud = lat, longitud = lon, ubicacionCapturada = true)
        }
        resolverDireccionDesdeGps(lat, lon)
    }

    fun resolverDireccionDesdeGps(lat: Double, lon: Double) {
        viewModelScope.launch {
            _uiState.update { it.copy(cargandoDireccionGps = true) }
            when (val res = repository.resolverDireccionGps(lat, lon)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            direccionGps = res.data.direccionCorta,
                            cargandoDireccionGps = false
                        )
                    }
                }

                is ApiResult.Error -> {
                    _uiState.update { it.copy(cargandoDireccionGps = false) }
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onTabSelected(tab: String) {
        _uiState.update { it.copy(tabActiva = tab, mensajeExito = null, mensajeErrorGeneral = null) }
    }

    /**
     * Valida el formulario con las tasas UF/USD activas, verifica anti-duplicidad en Room,
     * persiste localmente (Offline-First) y replica hacia la API REST / ngrok.
     */
    fun enviarRendicion(onSuccess: () -> Unit = {}) {
        val actual = _uiState.value
        val errorRut = GastoValidator.validarRutProveedor(actual.rutProveedor)
        val errorFolio = GastoValidator.validarFolioBoleta(actual.folioBoleta)
        val errorMonto = GastoValidator.validarMontoTextoSegunCategoria(
            montoTexto = actual.montoTexto,
            categoria = actual.categoriaCodigo,
            moneda = actual.moneda,
            tasaUfClp = actual.tasaUfClp,
            tasaUsdClp = actual.tasaUsdClp,
            topeOverrideClp = actual.catalogos.obtenerTopeCategoriaClp(actual.categoriaCodigo)
        )
        val errorFecha = GastoValidator.validarFechaGasto(actual.fechaGastoMillis)
        val errorFoto = GastoValidator.validarFotoComprobante(actual.fotoUri)

        if (errorRut != null || errorFolio != null || errorMonto != null || errorFecha != null || errorFoto != null) {
            _uiState.update {
                it.copy(
                    rutError = errorRut,
                    folioError = errorFolio,
                    montoError = errorMonto,
                    fechaError = errorFecha,
                    fotoError = errorFoto,
                    mensajeErrorGeneral = "Revisa los campos marcados en rojo antes de guardar la boleta.",
                    mensajeExito = null
                )
            }
            return
        }

        val montoOrig = actual.montoOriginalNumerico
        val montoClp = actual.montoConvertidoClp

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, mensajeErrorGeneral = null, mensajeExito = null) }

            val duplicada = repository.existeBoletaDuplicada(
                rutProveedor = actual.rutProveedor,
                folioBoleta = actual.folioBoleta,
                montoOriginal = montoOrig
            )
            if (duplicada) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        folioError = "Boleta duplicada: este RUT, Folio y Monto ya fue rendido",
                        mensajeErrorGeneral = "Alerta Anti-Fraude: La boleta Folio ${actual.folioBoleta} del RUT ${actual.rutProveedor} ya existe en Room."
                    )
                }
                return@launch
            }

            val rendicionExistenteId = actual.rendicionSeleccionadaId
            if (rendicionExistenteId != null) {
                repository.insertarGasto(
                    GastoEntity(
                        rendicionId = rendicionExistenteId,
                        rutProveedor = actual.rutProveedor.trim(),
                        folioBoleta = actual.folioBoleta.trim(),
                        fechaGastoMillis = actual.fechaGastoMillis,
                        categoria = actual.categoriaCodigo,
                        moneda = actual.moneda,
                        montoOriginal = montoOrig,
                        montoConvertidoClp = montoClp,
                        fotoUri = actual.fotoUri,
                        latitud = actual.latitud,
                        longitud = actual.longitud,
                        direccionGps = actual.direccionGps,
                        origenTeqRuta = false
                    )
                )
            } else {
                repository.registrarRendicionConGasto(
                    tecnicoId = activeTecnicoId,
                    nombreTecnico = activeNombreTecnico,
                    centroCosto = actual.centroCostoActivo,
                    medioPago = actual.medioPagoActivo,
                    rutProveedor = actual.rutProveedor.trim(),
                    folioBoleta = actual.folioBoleta.trim(),
                    fechaGastoMillis = actual.fechaGastoMillis,
                    categoria = actual.categoriaCodigo,
                    moneda = actual.moneda,
                    montoOriginal = montoOrig,
                    montoConvertidoClp = montoClp,
                    fotoUri = actual.fotoUri,
                    latitud = actual.latitud,
                    longitud = actual.longitud,
                    direccionGps = actual.direccionGps,
                    origenTeqRuta = false
                )
            }

            _uiState.update {
                TecnicoUiState(
                    nombreTecnicoActivo = actual.nombreTecnicoActivo,
                    emailTecnicoActivo = actual.emailTecnicoActivo,
                    inicialesTecnico = actual.inicialesTecnico,
                    centroCostoActivo = actual.centroCostoActivo,
                    medioPagoActivo = actual.medioPagoActivo,
                    catalogos = actual.catalogos,
                    tasaUfClp = actual.tasaUfClp,
                    tasaUsdClp = actual.tasaUsdClp,
                    fechaTasas = actual.fechaTasas,
                    fuenteTasas = actual.fuenteTasas,
                    tasasEnVivo = actual.tasasEnVivo,
                    isOnline = actual.isOnline,
                    tabActiva = "Inicio",
                    mensajeExito = "¡Boleta Folio ${actual.folioBoleta} registrada por ${GastoValidator.formatearClp(montoClp)} CLP!"
                )
            }
            onSuccess()
        }
    }
}

class TecnicoViewModelFactory(
    private val repository: TeqGastosRepository,
    private val tecnicoId: Int,
    private val nombreTecnico: String
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TecnicoViewModel::class.java)) {
            return TecnicoViewModel(repository, tecnicoId, nombreTecnico) as T
        }
        throw IllegalArgumentException("Clase ViewModel desconocida: ${modelClass.name}")
    }
}
