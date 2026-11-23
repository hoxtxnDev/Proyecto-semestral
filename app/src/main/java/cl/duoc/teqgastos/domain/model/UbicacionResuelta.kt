package cl.duoc.teqgastos.domain.model

import java.util.Locale

/**
 * Modelo de dominio puro que encapsula una coordenada GPS enriquecida con su dirección legible
 * mediante geocodificación inversa (OpenStreetMap Nominatim) o fallback offline.
 */
data class UbicacionResuelta(
    val latitud: Double,
    val longitud: Double,
    val direccionCorta: String,
    val direccionCompleta: String,
    val fuente: String,
    val esDesdeApi: Boolean
) {
    companion object {
        fun fallback(latitud: Double, longitud: Double): UbicacionResuelta {
            val esConcepcion = kotlin.math.abs(latitud - (-36.8270)) < 0.05 &&
                kotlin.math.abs(longitud - (-73.0503)) < 0.05
            val corta = if (esConcepcion) {
                "Concepción Centro, Biobío"
            } else {
                String.format(Locale.US, "GPS %.4f, %.4f", latitud, longitud)
            }
            val completa = if (esConcepcion) {
                "Plaza de la Independencia, Concepción, Región del Biobío, Chile"
            } else {
                String.format(Locale.US, "Coordenadas en terreno (%.5f, %.5f)", latitud, longitud)
            }
            return UbicacionResuelta(
                latitud = latitud,
                longitud = longitud,
                direccionCorta = corta,
                direccionCompleta = completa,
                fuente = "Fallback Offline GPS",
                esDesdeApi = false
            )
        }
    }
}
