package cl.duoc.teqgastos.data.remote.mapper

import cl.duoc.teqgastos.data.remote.dto.NominatimReverseDto
import cl.duoc.teqgastos.domain.model.UbicacionResuelta

/**
 * Mapper desacoplado entre la respuesta de OpenStreetMap Nominatim y el modelo de dominio [UbicacionResuelta].
 */
object GeocodingMapper {

    fun fromDto(
        dto: NominatimReverseDto,
        latitudOriginal: Double,
        longitudOriginal: Double
    ): UbicacionResuelta {
        val addr = dto.address
        val calle = listOfNotNull(
            addr?.road?.takeIf { it.isNotBlank() },
            addr?.houseNumber?.takeIf { it.isNotBlank() }
        ).joinToString(" ").trim()

        val localidad = addr?.city
            ?: addr?.town
            ?: addr?.municipality
            ?: addr?.village
            ?: addr?.suburb
            ?: addr?.state

        val referenciaPrincipal = calle.takeIf { it.isNotBlank() }
            ?: dto.name?.trim()?.takeIf { it.isNotBlank() && !it.equals(localidad, ignoreCase = true) }
            ?: addr?.neighbourhood?.trim()?.takeIf { it.isNotBlank() && !it.equals(localidad, ignoreCase = true) }
            ?: addr?.suburb?.trim()?.takeIf { it.isNotBlank() && !it.equals(localidad, ignoreCase = true) }

        val direccionCorta = listOfNotNull(
            referenciaPrincipal,
            localidad?.takeIf { it.isNotBlank() }
        ).joinToString(", ").ifBlank {
            dto.displayName
                ?.split(",")
                ?.take(2)
                ?.joinToString(", ") { it.trim() }
                ?.takeIf { it.isNotBlank() }
                ?: UbicacionResuelta.fallback(latitudOriginal, longitudOriginal).direccionCorta
        }

        val direccionCompleta = dto.displayName?.takeIf { it.isNotBlank() } ?: direccionCorta

        return UbicacionResuelta(
            latitud = dto.lat?.toDoubleOrNull() ?: latitudOriginal,
            longitud = dto.lon?.toDoubleOrNull() ?: longitudOriginal,
            direccionCorta = direccionCorta,
            direccionCompleta = direccionCompleta,
            fuente = "API OpenStreetMap Nominatim",
            esDesdeApi = true
        )
    }
}
