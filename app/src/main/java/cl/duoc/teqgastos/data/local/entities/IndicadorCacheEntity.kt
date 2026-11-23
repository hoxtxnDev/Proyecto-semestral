package cl.duoc.teqgastos.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entidad Room para persistir localmente en caché las últimas tasas oficiales UF y USD
 * obtenidas desde la API pública `mindicador.cl`, garantizando operación Offline-First.
 */
@Entity(tableName = "indicadores_cache")
data class IndicadorCacheEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    val valorUfClp: Double,
    val valorUsdClp: Double,
    val fechaIndicadores: String,
    val actualizadoEnMillis: Long,
    val fuente: String
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
