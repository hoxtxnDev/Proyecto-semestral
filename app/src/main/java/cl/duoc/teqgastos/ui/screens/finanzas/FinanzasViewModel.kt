package cl.duoc.teqgastos.ui.screens.finanzas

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
import cl.duoc.teqgastos.domain.validators.GastoValidator
import cl.duoc.teqgastos.utils.CsvExporter
import cl.duoc.teqgastos.utils.ResultadoExportacionCsv
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ItemReembolsoFinanzas(
    val rendicionId: Int,
    val nombreTecnico: String,
    val centroCosto: String,
    val medioPago: String,
    val rutProveedor: String,
    val folioBoleta: String,
    val fechaFormateada: String,
    val categoria: String,
    val montoTotalClp: Double,
    val estado: String,
    val codigoPagoFinanzas: String?,
    val syncStatus: String = RendicionEntity.SYNC_SINCRONIZADO,
    val remoteId: String? = null
)

data class FinanzasUiState(
    val codigoPago: String = "",
    val codigoPagoError: String? = null,
    val searchQuery: String = "",
    val mostrarPagadas: Boolean = false,
    val tabActiva: String = "Inicio",
    val isExporting: Boolean = false,
    val resultadoCsvDialog: ResultadoExportacionCsv? = null,
    val csvGenerado: String? = null,
    val loteErpRemotoId: String? = null,
    val sincronizandoApi: Boolean = false,
    val isOnline: Boolean = true,
    val mensajeExito: String? = null,
    val categoriasCatalogo: List<OpcionCatalogoUi> = CatalogosFormulario.DEFAULT_OFFLINE.categoriasGasto,
    val categoriaFiltroCodigo: String = "TODAS",
    val catalogosDesdeApi: Boolean = false
)

/**
 * ViewModel para el área de Finanzas, exportación `.CSV` y notificación de lotes ERP vía API REST / ngrok.
 */
class FinanzasViewModel(
    private val repository: TeqGastosRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        FinanzasUiState(isOnline = repository.isOnline.value)
    )
    val uiState: StateFlow<FinanzasUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
        viewModelScope.launch {
            repository.catalogosFormulario.collect { catalogos ->
                _uiState.update {
                    it.copy(
                        categoriasCatalogo = catalogos.categoriasGasto,
                        catalogosDesdeApi = catalogos.cargadoDesdeApi
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.sincronizarCatalogosFormulario()
            if (!ApiRuntimeConfig.useMockBackend) {
                repository.descargarRendicionesDesdeServidor(rol = UsuarioEntity.ROL_FINANZAS)
            }
        }
    }

    val itemsFinanzas: StateFlow<List<ItemReembolsoFinanzas>> = combine(
        repository.obtenerRendicionesPorEstados(
            listOf(
                RendicionEntity.ESTADO_APROBADA,
                RendicionEntity.ESTADO_PAGADA_ERP
            )
        ),
        repository.obtenerTodosLosGastos()
    ) { rendiciones, gastos ->
        val formatoFecha = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("es-CL"))
        val gastosPorRendicion = gastos.groupBy { it.rendicionId }

        rendiciones.map { rendicion ->
            val primerGasto = gastosPorRendicion[rendicion.id]?.firstOrNull()
            ItemReembolsoFinanzas(
                rendicionId = rendicion.id,
                nombreTecnico = rendicion.nombreTecnico,
                centroCosto = rendicion.centroCosto,
                medioPago = rendicion.medioPago,
                rutProveedor = primerGasto?.rutProveedor ?: "76.123.456-7",
                folioBoleta = primerGasto?.folioBoleta?.let {
                    if (it.startsWith("F-") || it.startsWith("B-")) it else "B-$it"
                } ?: "B-00${rendicion.id}",
                fechaFormateada = formatoFecha.format(Date(rendicion.fechaCreacion)),
                categoria = primerGasto?.categoria ?: GastoEntity.CAT_PEAJE_ESTACIONAMIENTO,
                montoTotalClp = rendicion.montoTotalClp,
                estado = rendicion.estado,
                codigoPagoFinanzas = rendicion.codigoPagoFinanzas,
                syncStatus = rendicion.syncStatus,
                remoteId = rendicion.remoteId
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun sincronizarConServidor() {
        viewModelScope.launch {
            _uiState.update { it.copy(sincronizandoApi = true) }
            repository.sincronizarCatalogosFormulario()
            val subidas = repository.sincronizarPendientesConServidor()
            val bajadas = repository.descargarRendicionesDesdeServidor(rol = UsuarioEntity.ROL_FINANZAS)
            val mensaje = when {
                subidas is ApiResult.Success && bajadas is ApiResult.Success ->
                    "Consolidado Finanzas sincronizado (${bajadas.data} consultada(s), ${subidas.data} enviada(s))."
                bajadas is ApiResult.Error -> "Respaldo offline activo: ${bajadas.message}"
                subidas is ApiResult.Error -> "Respaldo offline activo: ${subidas.message}"
                else -> "Sincronización completada."
            }
            _uiState.update {
                it.copy(
                    sincronizandoApi = false,
                    mensajeExito = mensaje
                )
            }
        }
    }

    fun onCodigoPagoChange(nuevoCodigo: String) {
        val error = GastoValidator.validarCodigoPagoErp(nuevoCodigo)
        _uiState.update {
            it.copy(
                codigoPago = nuevoCodigo,
                codigoPagoError = error,
                mensajeExito = null
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onCategoriaFiltroChange(codigo: String) {
        _uiState.update { it.copy(categoriaFiltroCodigo = codigo) }
    }

    fun alternarFiltroPagadas() {
        _uiState.update { it.copy(mostrarPagadas = !it.mostrarPagadas) }
    }

    fun onTabSelected(tab: String) {
        _uiState.update {
            it.copy(
                tabActiva = tab,
                mostrarPagadas = when (tab) {
                    "Rendiciones" -> true
                    "Inicio" -> false
                    else -> it.mostrarPagadas
                }
            )
        }
    }

    fun cerrarDialogoCsv() {
        _uiState.update { it.copy(resultadoCsvDialog = null) }
    }

    /**
     * Valida el código ERP, genera el archivo `.CSV` físico en el dispositivo,
     * persiste el pago en Room y notifica el lote a `POST /finanzas/erp/exportar` (ngrok / Mock REST).
     */
    fun exportarErpCsv(context: Context) {
        val actual = _uiState.value
        val errorCodigo = GastoValidator.validarCodigoPagoErp(actual.codigoPago)
        if (errorCodigo != null) {
            _uiState.update { it.copy(codigoPagoError = errorCodigo) }
            return
        }

        val aprobadas = itemsFinanzas.value.filter { it.estado == RendicionEntity.ESTADO_APROBADA }
        if (aprobadas.isEmpty()) {
            _uiState.update {
                it.copy(codigoPagoError = "No existen rendiciones aprobadas pendientes para exportar")
            }
            return
        }

        val codigoLimpio = actual.codigoPago.trim()

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }

            val resultado = CsvExporter.generarArchivoCsvErp(
                context = context,
                items = aprobadas,
                codigoPagoErp = codigoLimpio
            )

            val idsProcesar = aprobadas.map { it.rendicionId }

            val respuestaApi = repository.exportarLoteErpApi(
                rendicionIds = idsProcesar,
                codigoPagoErp = codigoLimpio,
                montoTotalClp = resultado.montoTotalExportadoClp
            )

            val loteId = (respuestaApi as? ApiResult.Success)?.data?.loteId
            val detalleLote = if (loteId != null) " · Lote API: $loteId" else " · Guardado local"

            _uiState.update {
                it.copy(
                    isExporting = false,
                    codigoPago = "",
                    codigoPagoError = null,
                    mostrarPagadas = true,
                    resultadoCsvDialog = resultado,
                    csvGenerado = resultado.contenidoCsv,
                    loteErpRemotoId = loteId,
                    mensajeExito = "Archivo ${resultado.nombreArchivo} guardado y ${resultado.cantidadRegistros} rendición(es) pagada(s)$detalleLote."
                )
            }
        }
    }

    /**
     * Variante sin `Context` para procesar el cierre ERP directamente contra Room + API REST / ngrok
     * (también facilita pruebas unitarias puras en JVM).
     */
    fun procesarCierreErpApi() {
        val actual = _uiState.value
        val errorCodigo = GastoValidator.validarCodigoPagoErp(actual.codigoPago)
        if (errorCodigo != null) {
            _uiState.update { it.copy(codigoPagoError = errorCodigo) }
            return
        }

        val aprobadas = itemsFinanzas.value.filter { it.estado == RendicionEntity.ESTADO_APROBADA }
        if (aprobadas.isEmpty()) {
            _uiState.update {
                it.copy(codigoPagoError = "No existen rendiciones aprobadas para exportar")
            }
            return
        }

        val codigoLimpio = actual.codigoPago.trim()
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val res = repository.exportarLoteErpApi(
                rendicionIds = aprobadas.map { it.rendicionId },
                codigoPagoErp = codigoLimpio,
                montoTotalClp = aprobadas.sumOf { it.montoTotalClp }
            )
            val loteId = (res as? ApiResult.Success)?.data?.loteId
            _uiState.update {
                it.copy(
                    isExporting = false,
                    mostrarPagadas = true,
                    loteErpRemotoId = loteId,
                    mensajeExito = if (loteId != null) {
                        "Lote ERP $loteId confirmado por API (${aprobadas.size} rendición(es))."
                    } else {
                        "Pago ERP guardado localmente en Room (${aprobadas.size} rendición(es))."
                    }
                )
            }
        }
    }
}

class FinanzasViewModelFactory(
    private val repository: TeqGastosRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FinanzasViewModel::class.java)) {
            return FinanzasViewModel(repository) as T
        }
        throw IllegalArgumentException("Clase ViewModel desconocida: ${modelClass.name}")
    }
}
