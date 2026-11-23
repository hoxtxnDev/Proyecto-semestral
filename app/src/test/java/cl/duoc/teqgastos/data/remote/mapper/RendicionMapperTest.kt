package cl.duoc.teqgastos.data.remote.mapper

import cl.duoc.teqgastos.data.local.entities.GastoEntity
import cl.duoc.teqgastos.data.local.entities.RendicionEntity
import cl.duoc.teqgastos.data.local.entities.UsuarioEntity
import cl.duoc.teqgastos.data.remote.dto.RendicionDto
import cl.duoc.teqgastos.data.remote.dto.TeqRutaTrasladoDto
import cl.duoc.teqgastos.data.remote.dto.UsuarioDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias de Módulo 2/3: Mappers DTO <-> Entity para Usuarios, Rendiciones, Gastos y TeqRuta.
 */
class RendicionMapperTest {

    @Test
    fun usuarioDtoToEntity_conservaCamposYPasswordLocal() {
        val dto = UsuarioDto(
            id = 2,
            nombre = "Andrea Soto",
            email = "jefatura@teqmed.cl",
            rol = UsuarioEntity.ROL_JEFATURA,
            centroCostoAutorizado = "CC-MANT-CLINICO-01"
        )
        val entity = RendicionMapper.usuarioDtoToEntity(dto, "123456")
        assertEquals(2, entity.id)
        assertEquals("Andrea Soto", entity.nombre)
        assertEquals("123456", entity.password)
        assertEquals(UsuarioEntity.ROL_JEFATURA, entity.rol)
    }

    @Test
    fun rendicionDtoToEntity_asignaRemoteIdYSyncStatus() {
        val dto = RendicionDto(
            id = 15,
            remoteId = "SRV-REND-15",
            tecnicoId = 1,
            nombreTecnico = "Carlos Muñoz",
            centroCosto = "CC-104",
            medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
            fechaCreacion = 1_700_000_000_000L,
            montoTotalClp = 27300.0,
            estado = RendicionEntity.ESTADO_PENDIENTE_JEFATURA
        )
        val entity = RendicionMapper.rendicionDtoToEntity(dto, ahoraMillis = 1_700_000_500_000L)
        assertEquals(15, entity.id)
        assertEquals("SRV-REND-15", entity.remoteId)
        assertEquals(RendicionEntity.SYNC_SINCRONIZADO, entity.syncStatus)
        assertEquals(1_700_000_500_000L, entity.ultimaSincronizacionMillis)
    }

    @Test
    fun gastoEntityADtoYViceversa_preservaDireccionGpsYCampos() {
        val original = GastoEntity(
            id = 7,
            rendicionId = 3,
            rutProveedor = "76.123.456-7",
            folioBoleta = "9912",
            fechaGastoMillis = 1_700_000_000_000L,
            categoria = GastoEntity.CAT_ALIMENTACION,
            moneda = GastoEntity.MONEDA_USD,
            montoOriginal = 12.0,
            montoConvertidoClp = 11400.0,
            fotoUri = "content://boleta.jpg",
            latitud = -36.8270,
            longitud = -73.0503,
            direccionGps = "Av. Bernardo O'Higgins 450, Concepción",
            origenTeqRuta = false
        )

        val dto = RendicionMapper.gastoEntityToDto(original)
        val reconvertido = RendicionMapper.gastoDtoToEntity(dto)

        assertEquals(original, reconvertido)
        assertEquals("Av. Bernardo O'Higgins 450, Concepción", reconvertido.direccionGps)
    }

    @Test
    fun teqRutaDtoToGastos_generaPeajeYCombustibleConDireccionGps() {
        val dto = TeqRutaTrasladoDto(
            codigoRuta = "TEQRUTA-BIO-900",
            origen = "Concepción",
            destino = "Talcahuano",
            distanciaKm = 25.0,
            peajeClp = 4800.0,
            combustibleClp = 22500.0,
            rutPeaje = "76.543.210-K",
            rutCombustible = "99.520.000-7",
            folioPeaje = "80900",
            folioCombustible = "90900",
            latitud = -36.8270,
            longitud = -73.0503,
            direccionGps = "Autopista Concepción - Talcahuano",
            timestampMillis = 1_700_000_000_000L
        )

        val gastos = RendicionMapper.teqRutaDtoToGastos(dto, rendicionId = 42)
        assertEquals(2, gastos.size)
        assertTrue(gastos.all { it.rendicionId == 42 && it.origenTeqRuta })
        assertEquals(GastoEntity.CAT_PEAJE_ESTACIONAMIENTO, gastos[0].categoria)
        assertEquals(4800.0, gastos[0].montoConvertidoClp, 0.001)
        assertEquals(GastoEntity.CAT_COMBUSTIBLE, gastos[1].categoria)
        assertEquals(22500.0, gastos[1].montoConvertidoClp, 0.001)
        assertEquals("Autopista Concepción - Talcahuano", gastos[0].direccionGps)
    }
}
