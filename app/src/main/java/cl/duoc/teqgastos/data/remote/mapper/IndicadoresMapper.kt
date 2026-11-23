package cl.duoc.teqgastos.data.remote.mapper

import cl.duoc.teqgastos.data.local.entities.IndicadorCacheEntity
import cl.duoc.teqgastos.data.remote.dto.MindicadorResponseDto
import cl.duoc.teqgastos.domain.model.TasasCambio
import cl.duoc.teqgastos.domain.validators.GastoValidator

/**
 * Mapper desacoplado entre el DTO de `mindicador.cl`, la caché local Room [IndicadorCacheEntity]
 * y el modelo de dominio [TasasCambio].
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

    fun toCacheEntity(tasas: TasasCambio): IndicadorCacheEntity =
        IndicadorCacheEntity(
            id = IndicadorCacheEntity.SINGLETON_ID,
            valorUfClp = tasas.valorUfClp,
            valorUsdClp = tasas.valorUsdClp,
            fechaIndicadores = tasas.fechaIndicadores,
            actualizadoEnMillis = tasas.actualizadoEnMillis,
            fuente = tasas.fuente
        )

    fun fromCacheEntity(
        entity: IndicadorCacheEntity,
        esEnVivo: Boolean = true
    ): TasasCambio =
        TasasCambio(
            valorUfClp = entity.valorUfClp,
            valorUsdClp = entity.valorUsdClp,
            fechaIndicadores = entity.fechaIndicadores,
            actualizadoEnMillis = entity.actualizadoEnMillis,
            fuente = entity.fuente,
            esEnVivo = esEnVivo && entity.actualizadoEnMillis > 0L
        )
}
