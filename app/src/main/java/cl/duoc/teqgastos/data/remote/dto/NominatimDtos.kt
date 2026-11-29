package cl.duoc.teqgastos.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTO de respuesta para OpenStreetMap Nominatim (`GET /reverse?format=jsonv2`).
 */
@Serializable
data class NominatimReverseDto(
    @SerialName("place_id")
    val placeId: Long? = null,
    val name: String? = null,
    @SerialName("display_name")
    val displayName: String? = null,
    val lat: String? = null,
    val lon: String? = null,
    val address: NominatimAddressDto? = null
)

/**
 * Desglose estructurado de dirección postal devuelto por Nominatim.
 */
@Serializable
data class NominatimAddressDto(
    val road: String? = null,
    @SerialName("house_number")
    val houseNumber: String? = null,
    val neighbourhood: String? = null,
    val suburb: String? = null,
    val city: String? = null,
    val town: String? = null,
    val village: String? = null,
    val municipality: String? = null,
    val state: String? = null,
    val country: String? = null
)
