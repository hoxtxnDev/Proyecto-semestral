package cl.duoc.teqgastos.data.remote.mapper

import cl.duoc.teqgastos.data.local.entities.GastoEntity
import cl.duoc.teqgastos.data.local.entities.RendicionEntity
import cl.duoc.teqgastos.data.local.entities.UsuarioEntity
import cl.duoc.teqgastos.data.remote.dto.CatalogosFormularioDto
import cl.duoc.teqgastos.data.remote.dto.CrearRendicionRequestDto
import cl.duoc.teqgastos.data.remote.dto.GastoDto
import cl.duoc.teqgastos.data.remote.dto.OpcionCatalogoDto
import cl.duoc.teqgastos.data.remote.dto.RendicionDto
import cl.duoc.teqgastos.data.remote.dto.TeqRutaTrasladoDto
import cl.duoc.teqgastos.data.remote.dto.UsuarioDto
import cl.duoc.teqgastos.domain.model.CatalogosFormulario
import cl.duoc.teqgastos.domain.model.OpcionCatalogoUi

/**
 * Mappers bidireccionales entre DTOs de la API REST de TeqGastos y las entidades Room locales.
 * Mantiene desacoplado el contrato JSON remoto del esquema de base de datos SQLite.
 */
object RendicionMapper {

    fun usuarioDtoToEntity(dto: UsuarioDto, passwordLocal: String): UsuarioEntity =
        UsuarioEntity(
            id = dto.id,
            nombre = dto.nombre,
            email = dto.email,
            password = passwordLocal,
            rol = dto.rol,
            centroCostoAutorizado = dto.centroCostoAutorizado
        )

    fun rendicionEntityToCreateRequest(
        entity: RendicionEntity,
        gastos: List<GastoEntity> = emptyList()
    ): CrearRendicionRequestDto = CrearRendicionRequestDto(
        tecnicoId = entity.tecnicoId,
        nombreTecnico = entity.nombreTecnico,
        centroCosto = entity.centroCosto,
        medioPago = entity.medioPago,
        fechaCreacion = entity.fechaCreacion,
        montoTotalClp = entity.montoTotalClp,
        estado = entity.estado,
        gastos = gastos.map { gastoEntityToDto(it) }
    )

    fun rendicionDtoToEntity(
        dto: RendicionDto,
        syncStatus: String = RendicionEntity.SYNC_SINCRONIZADO,
        ahoraMillis: Long = System.currentTimeMillis()
    ): RendicionEntity =
        RendicionEntity(
            id = dto.id,
            tecnicoId = dto.tecnicoId,
            nombreTecnico = dto.nombreTecnico,
            centroCosto = dto.centroCosto,
            medioPago = dto.medioPago,
            fechaCreacion = dto.fechaCreacion,
            montoTotalClp = dto.montoTotalClp,
            estado = dto.estado,
            comentarioRevision = dto.comentarioRevision,
            codigoPagoFinanzas = dto.codigoPagoFinanzas,
            syncStatus = syncStatus,
            remoteId = dto.remoteId ?: "SRV-REND-${dto.id}",
            ultimaSincronizacionMillis = ahoraMillis
        )

    fun gastoEntityToDto(entity: GastoEntity): GastoDto =
        GastoDto(
            id = entity.id,
            rendicionId = entity.rendicionId,
            rutProveedor = entity.rutProveedor,
            folioBoleta = entity.folioBoleta,
            fechaGastoMillis = entity.fechaGastoMillis,
            categoria = entity.categoria,
            moneda = entity.moneda,
            montoOriginal = entity.montoOriginal,
            montoConvertidoClp = entity.montoConvertidoClp,
            fotoUri = entity.fotoUri,
            latitud = entity.latitud,
            longitud = entity.longitud,
            direccionGps = entity.direccionGps,
            origenTeqRuta = entity.origenTeqRuta
        )

    fun gastoDtoToEntity(dto: GastoDto, rendicionIdOverride: Int? = null): GastoEntity =
        GastoEntity(
            id = dto.id,
            rendicionId = rendicionIdOverride ?: dto.rendicionId,
            rutProveedor = dto.rutProveedor,
            folioBoleta = dto.folioBoleta,
            fechaGastoMillis = dto.fechaGastoMillis,
            categoria = dto.categoria,
            moneda = dto.moneda,
            montoOriginal = dto.montoOriginal,
            montoConvertidoClp = dto.montoConvertidoClp,
            fotoUri = dto.fotoUri,
            latitud = dto.latitud,
            longitud = dto.longitud,
            direccionGps = dto.direccionGps,
            origenTeqRuta = dto.origenTeqRuta
        )

    /**
     * Convierte un traslado remoto obtenido desde `GET /teqruta/traslados/ultimo`
     * en los dos ítems de gasto locales (Peaje y Combustible).
     */
    fun teqRutaDtoToGastos(
        dto: TeqRutaTrasladoDto,
        rendicionId: Int
    ): List<GastoEntity> {
        val gastoPeaje = GastoEntity(
            rendicionId = rendicionId,
            rutProveedor = dto.rutPeaje,
            folioBoleta = dto.folioPeaje,
            fechaGastoMillis = dto.timestampMillis,
            categoria = GastoEntity.CAT_PEAJE_ESTACIONAMIENTO,
            moneda = GastoEntity.MONEDA_CLP,
            montoOriginal = dto.peajeClp,
            montoConvertidoClp = dto.peajeClp,
            fotoUri = "content://cl.duoc.teqgastos.fileprovider/boletas_cache/teqruta_peaje_${dto.folioPeaje}.jpg",
            latitud = dto.latitud,
            longitud = dto.longitud,
            direccionGps = dto.direccionGps ?: "${dto.origen} → ${dto.destino}",
            origenTeqRuta = true
        )
        val gastoCombustible = GastoEntity(
            rendicionId = rendicionId,
            rutProveedor = dto.rutCombustible,
            folioBoleta = dto.folioCombustible,
            fechaGastoMillis = dto.timestampMillis,
            categoria = GastoEntity.CAT_COMBUSTIBLE,
            moneda = GastoEntity.MONEDA_CLP,
            montoOriginal = dto.combustibleClp,
            montoConvertidoClp = dto.combustibleClp,
            fotoUri = "content://cl.duoc.teqgastos.fileprovider/boletas_cache/teqruta_combustible_${dto.folioCombustible}.jpg",
            latitud = dto.latitud,
            longitud = dto.longitud,
            direccionGps = dto.direccionGps ?: "${dto.origen} → ${dto.destino}",
            origenTeqRuta = true
        )
        return listOf(gastoPeaje, gastoCombustible)
    }

    fun opcionCatalogoDtoToUi(dto: OpcionCatalogoDto): OpcionCatalogoUi =
        OpcionCatalogoUi(
            id = dto.id,
            tipo = dto.tipo,
            codigo = dto.codigo,
            etiqueta = dto.etiqueta,
            topeMaximoClp = dto.topeMaximoClp,
            subtitulo = dto.subtitulo,
            orden = dto.orden
        )

    fun catalogosDtoToDomain(dto: CatalogosFormularioDto): CatalogosFormulario {
        val fallback = CatalogosFormulario.DEFAULT_OFFLINE
        return CatalogosFormulario(
            centrosCosto = dto.centrosCosto.map(::opcionCatalogoDtoToUi).ifEmpty { fallback.centrosCosto },
            mediosPago = dto.mediosPago.map(::opcionCatalogoDtoToUi).ifEmpty { fallback.mediosPago },
            categoriasGasto = dto.categoriasGasto.map(::opcionCatalogoDtoToUi).ifEmpty { fallback.categoriasGasto },
            monedas = dto.monedas.map(::opcionCatalogoDtoToUi).ifEmpty { fallback.monedas },
            motivosRevision = dto.motivosRevision.map(::opcionCatalogoDtoToUi).ifEmpty { fallback.motivosRevision },
            fuente = dto.fuente.ifBlank { "Spring Boot API" },
            cargadoDesdeApi = true
        )
    }
}
