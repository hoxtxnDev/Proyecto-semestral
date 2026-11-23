package cl.duoc.teqgastos.data.remote.mapper

import cl.duoc.teqgastos.data.remote.dto.MindicadorResponseDto
import cl.duoc.teqgastos.domain.model.TasasCambio
import cl.duoc.teqgastos.domain.validators.GastoValidator

/**
 * Mapper desacoplado entre el DTO de `mindicador.cl` y el modelo de dominio [TasasCambio].
 * Valida rangos positivos para evitar corrupción de cálculos financieros si algún campo viene nulo o 0.
 */
object IndicadoresMapper {

    fun fromDto(
        dto: MindicadorResponseDto,
        ahoraMillis: Long = System.currentTimeMillis()
    ): TasasCambio {
        val ufValida = dto.uf?.valor?.takeIf { it > 0.0 } ?: GastoValidator.TASA_UF_CLP_DEFAULT
        val usdValido = dto.dolar?.valor?.takeIf { it > 0.0 } ?: GastoValidator.TASA_USD_CLP_DEFAULT
        val esEnVivo = (dto.uf?.valor ?: 0.0) > 0.0 && (dto.dolar?.valor ?: 0.0) > 0.0

        val fechaLimpia = (dto.uf?.fecha?.takeIf { it.isNotBlank() } ?: dto.fecha)
            .substringBefore("T")
            .ifBlank { "Hoy" }

        return TasasCambio(
            valorUfClp = ufValida,
            valorUsdClp = usdValido,
            fechaIndicadores = fechaLimpia,
            actualizadoEnMillis = ahoraMillis,
            fuente = if (esEnVivo) "API mindicador.cl" else "Respaldo Offline TEQMED",
            esEnVivo = esEnVivo
        )
    }
}
