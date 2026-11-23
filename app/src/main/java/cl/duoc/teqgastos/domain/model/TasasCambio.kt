package cl.duoc.teqgastos.domain.model

import cl.duoc.teqgastos.domain.validators.GastoValidator

/**
 * Modelo de dominio puro para las tasas de conversión de divisas en Chile (UF y USD a CLP).
 * Permite operar con valores en vivo desde `mindicador.cl` y degradar con seguridad a caché u offline.
 */
data class TasasCambio(
    val valorUfClp: Double,
    val valorUsdClp: Double,
    val fechaIndicadores: String,
    val actualizadoEnMillis: Long,
    val fuente: String,
    val esEnVivo: Boolean
) {
    companion object {
        val DEFAULT_OFFLINE = TasasCambio(
            valorUfClp = GastoValidator.TASA_UF_CLP_DEFAULT,
            valorUsdClp = GastoValidator.TASA_USD_CLP_DEFAULT,
            fechaIndicadores = "Referencia offline",
            actualizadoEnMillis = 0L,
            fuente = "Respaldo Offline TEQMED",
            esEnVivo = false
        )
    }
}
