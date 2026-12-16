package cl.duoc.teqgastos.domain.model

import cl.duoc.teqgastos.data.local.entities.GastoEntity
import cl.duoc.teqgastos.data.local.entities.RendicionEntity

/**
 * Opción individual de un Combo Box / selector traída desde la API REST (`GET /api/v1/catalogos`).
 */
data class OpcionCatalogoUi(
    val id: Int = 0,
    val tipo: String,
    val codigo: String,
    val etiqueta: String,
    val topeMaximoClp: Double? = null,
    val subtitulo: String? = null,
    val orden: Int = 0
)

/**
 * Catálogo unificado de opciones dinámicas para todos los Combo Boxes de la aplicación móvil.
 * Se carga desde `GET /api/v1/catalogos` (tabla H2 `CATALOGO_OPCIONES` en Spring Boot)
 * y conserva un respaldo local seguro si el dispositivo inicia sin conectividad.
 */
data class CatalogosFormulario(
    val centrosCosto: List<OpcionCatalogoUi>,
    val mediosPago: List<OpcionCatalogoUi>,
    val categoriasGasto: List<OpcionCatalogoUi>,
    val monedas: List<OpcionCatalogoUi>,
    val motivosRevision: List<OpcionCatalogoUi>,
    val fuente: String,
    val cargadoDesdeApi: Boolean
) {
    fun buscarCategoria(codigo: String): OpcionCatalogoUi? =
        categoriasGasto.firstOrNull { it.codigo.equals(codigo.trim(), ignoreCase = true) }

    fun obtenerTopeCategoriaClp(codigo: String): Double? =
        buscarCategoria(codigo)?.topeMaximoClp

    companion object {
        val DEFAULT_OFFLINE = CatalogosFormulario(
            centrosCosto = listOf(
                OpcionCatalogoUi(1, "CENTRO_COSTO", "CC-104 · Operaciones Concepción", "CC-104 · Operaciones Concepción", null, "Sede Central Biobío", 1),
                OpcionCatalogoUi(2, "CENTRO_COSTO", "CC-MANT-CLINICO-01 · Hospital Regional", "CC-MANT-CLINICO-01 · Hospital Regional", null, "Soporte Imagenología", 2),
                OpcionCatalogoUi(3, "CENTRO_COSTO", "CC-208 · Soporte Biomédico Sur", "CC-208 · Soporte Biomédico Sur", null, "Terreno Los Ángeles / Chillán", 3)
            ),
            mediosPago = listOf(
                OpcionCatalogoUi(4, "MEDIO_PAGO", RendicionEntity.MEDIO_FONDO_POR_RENDIR, "Fondo por Rendir", null, "Asignación anticipada técnico", 1),
                OpcionCatalogoUi(5, "MEDIO_PAGO", RendicionEntity.MEDIO_TARJETA_CORPORATIVA, "Tarjeta Corporativa", null, "Cargo directo TEQMED SPA", 2),
                OpcionCatalogoUi(6, "MEDIO_PAGO", RendicionEntity.MEDIO_DINERO_PROPIO, "Dinero Propio (Reembolso)", null, "Reembolso vía nómina ERP", 3)
            ),
            categoriasGasto = listOf(
                OpcionCatalogoUi(7, "CATEGORIA_GASTO", GastoEntity.CAT_ALIMENTACION, "Alimentación", 15_000.0, "$15.000/día", 1),
                OpcionCatalogoUi(8, "CATEGORIA_GASTO", GastoEntity.CAT_ALOJAMIENTO, "Alojamiento", 65_000.0, "$65.000/noche", 2),
                OpcionCatalogoUi(9, "CATEGORIA_GASTO", GastoEntity.CAT_COMBUSTIBLE, "Combustible", 60_000.0, "$60.000/carga", 3),
                OpcionCatalogoUi(10, "CATEGORIA_GASTO", GastoEntity.CAT_PEAJE_ESTACIONAMIENTO, "Peaje / Estac.", 25_000.0, "$25.000/evento", 4),
                OpcionCatalogoUi(11, "CATEGORIA_GASTO", GastoEntity.CAT_INSUMOS, "Insumos", 50_000.0, "$50.000/compra", 5)
            ),
            monedas = listOf(
                OpcionCatalogoUi(12, "MONEDA", GastoEntity.MONEDA_CLP, "CLP", null, "Peso Chileno", 1),
                OpcionCatalogoUi(13, "MONEDA", GastoEntity.MONEDA_UF, "UF", null, "Unidad de Fomento", 2),
                OpcionCatalogoUi(14, "MONEDA", GastoEntity.MONEDA_USD, "USD", null, "Dólar Observado", 3)
            ),
            motivosRevision = listOf(
                OpcionCatalogoUi(15, "MOTIVO_REVISION", "COMPROBANTE_ILEGIBLE", "Comprobante fotográfico ilegible o borroso", null, "Solicitar nueva fotografía", 1),
                OpcionCatalogoUi(16, "MOTIVO_REVISION", "SUPERA_TOPE", "Monto excede tope corporativo autorizado por TEQMED SPA", null, "Requiere ajuste o rechazo", 2),
                OpcionCatalogoUi(17, "MOTIVO_REVISION", "FALTA_OT_CLINICA", "Falta indicar número de Orden de Trabajo clínica", null, "Observación subsanable", 3),
                OpcionCatalogoUi(18, "MOTIVO_REVISION", "FOLIO_NO_COINCIDE", "RUT o folio ingresado no coincide con boleta adjunta", null, "Corregir datos tributarios", 4)
            ),
            fuente = "Respaldo Offline TEQMED",
            cargadoDesdeApi = false
        )
    }
}
