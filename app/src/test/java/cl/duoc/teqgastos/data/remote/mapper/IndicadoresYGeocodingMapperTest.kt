package cl.duoc.teqgastos.data.remote.mapper

import cl.duoc.teqgastos.data.remote.dto.IndicadorItemDto
import cl.duoc.teqgastos.data.remote.dto.MindicadorResponseDto
import cl.duoc.teqgastos.data.remote.dto.NominatimAddressDto
import cl.duoc.teqgastos.data.remote.dto.NominatimReverseDto
import cl.duoc.teqgastos.domain.model.SyncEstado
import cl.duoc.teqgastos.domain.model.UbicacionResuelta
import cl.duoc.teqgastos.domain.validators.GastoValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias para [IndicadoresMapper], [GeocodingMapper], [UbicacionResuelta] y [SyncEstado].
 */
class IndicadoresYGeocodingMapperTest {

    @Test
    fun indicadoresMapper_convierteDtoACacheYDominioCorrectamente() {
        val dto = MindicadorResponseDto(
            version = "1.7.0",
            autor = "mindicador.cl",
            fecha = "2026-11-29T17:00:00.000Z",
            uf = IndicadorItemDto(codigo = "uf", valor = 41433.0, fecha = "2026-11-29T03:00:00.000Z"),
            dolar = IndicadorItemDto(codigo = "dolar", valor = 1037.91, fecha = "2026-11-27T03:00:00.000Z")
        )

        val tasas = IndicadoresMapper.fromDto(dto, ahoraMillis = 1_764_000_000_000L)
        assertEquals(41433.0, tasas.valorUfClp, 0.001)
        assertEquals(1037.91, tasas.valorUsdClp, 0.001)
        assertEquals("2026-11-29", tasas.fechaIndicadores)
        assertTrue(tasas.esEnVivo)

        val cacheEntity = IndicadoresMapper.toCacheEntity(tasas)
        val restauradas = IndicadoresMapper.fromCacheEntity(cacheEntity, esEnVivo = true)
        assertEquals(tasas.valorUfClp, restauradas.valorUfClp, 0.001)
        assertEquals(tasas.valorUsdClp, restauradas.valorUsdClp, 0.001)
        assertTrue(restauradas.esEnVivo)
    }

    @Test
    fun indicadoresMapper_usaValoresDefaultCuandoIndicadoresSonCeroONegativos() {
        val dtoInvalido = MindicadorResponseDto(
            uf = IndicadorItemDto(valor = -10.0),
            dolar = IndicadorItemDto(valor = 0.0)
        )
        val tasas = IndicadoresMapper.fromDto(dtoInvalido)
        assertEquals(GastoValidator.TASA_UF_CLP_DEFAULT, tasas.valorUfClp, 0.001)
        assertEquals(GastoValidator.TASA_USD_CLP_DEFAULT, tasas.valorUsdClp, 0.001)
        assertFalse(tasas.esEnVivo)
    }

    @Test
    fun geocodingMapper_resuelveBarrioOLugarCuandoNoVieneCalleEnNominatim() {
        val dtoPlazaConcepcion = NominatimReverseDto(
            placeId = 618269L,
            name = "",
            displayName = "Centro, Concepción, Provincia de Concepción, Región del Biobío, Chile",
            lat = "-36.8270705",
            lon = "-73.0500469",
            address = NominatimAddressDto(
                neighbourhood = "Centro",
                city = "Concepción",
                state = "Región del Biobío",
                country = "Chile"
            )
        )

        val ubicacion = GeocodingMapper.fromDto(dtoPlazaConcepcion, -36.8270, -73.0503)
        assertEquals("Centro, Concepción", ubicacion.direccionCorta)
        assertTrue(ubicacion.esDesdeApi)

        val dtoHospital = NominatimReverseDto(
            name = "Hospital Regional Guillermo Grant Benavente",
            address = NominatimAddressDto(city = "Concepción")
        )
        val ubicacionHospital = GeocodingMapper.fromDto(dtoHospital, -36.8290, -73.0401)
        assertEquals("Hospital Regional Guillermo Grant Benavente, Concepción", ubicacionHospital.direccionCorta)
    }

    @Test
    fun ubicacionResueltaFallback_distingueConcepcionDeOtrasCoordenadas() {
        val enConce = UbicacionResuelta.fallback(-36.8270, -73.0503)
        assertEquals("Concepción Centro, Biobío", enConce.direccionCorta)
        assertFalse(enConce.esDesdeApi)

        val enSantiago = UbicacionResuelta.fallback(-33.4489, -70.6693)
        assertTrue(enSantiago.direccionCorta.startsWith("GPS -33.4489"))
        assertFalse(enSantiago.esDesdeApi)
    }

    @Test
    fun syncEstado_mapeaCodigosYUsaPendientePorDefecto() {
        assertEquals(SyncEstado.SINCRONIZADO, SyncEstado.fromCodigo("SINCRONIZADO"))
        assertEquals(SyncEstado.ERROR_SYNC, SyncEstado.fromCodigo("error_sync"))
        assertEquals(SyncEstado.PENDIENTE_SYNC, SyncEstado.fromCodigo(null))
        assertEquals(SyncEstado.PENDIENTE_SYNC, SyncEstado.fromCodigo("DESCONOCIDO"))
    }
}
