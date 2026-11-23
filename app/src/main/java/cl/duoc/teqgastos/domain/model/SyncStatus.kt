package cl.duoc.teqgastos.domain.model

/**
 * Estados de sincronización entre la base local Room (Offline-First) y la API REST corporativa / ngrok.
 */
enum class SyncEstado(val codigo: String, val etiqueta: String) {
    SINCRONIZADO("SINCRONIZADO", "Sincronizado"),
    PENDIENTE_SYNC("PENDIENTE_SYNC", "Pendiente Sync"),
    ERROR_SYNC("ERROR_SYNC", "Error Sync");

    companion object {
        fun fromCodigo(codigo: String?): SyncEstado =
            entries.firstOrNull { it.codigo.equals(codigo, ignoreCase = true) } ?: PENDIENTE_SYNC
    }
}

/**
 * Resumen observable del estado de conectividad y sincronización API para las vistas de la aplicación.
 */
data class ApiSyncSummary(
    val totalPendientes: Int = 0,
    val totalSincronizadas: Int = 0,
    val ultimaSincronizacionMillis: Long? = null,
    val isOnline: Boolean = true,
    val useMockBackend: Boolean = true,
    val backendBaseUrl: String = ""
)
