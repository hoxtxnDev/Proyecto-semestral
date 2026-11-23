package cl.duoc.teqgastos.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTO de respuesta para el endpoint público `GET https://mindicador.cl/api`.
 * Expone los indicadores económicos diarios oficiales de Chile (UF, Dólar observado, UTM).
 */
@Serializable
data class MindicadorResponseDto(
    val version: String = "",
    val autor: String = "",
    val fecha: String = "",
    val uf: IndicadorItemDto? = null,
    val dolar: IndicadorItemDto? = null,
    val utm: IndicadorItemDto? = null
)

/**
 * DTO de un indicador individual dentro de la respuesta de `mindicador.cl`.
 */
@Serializable
data class IndicadorItemDto(
    val codigo: String = "",
    val nombre: String = "",
    @SerialName("unidad_medida")
    val unidadMedida: String = "",
    val fecha: String = "",
    val valor: Double = 0.0
)
