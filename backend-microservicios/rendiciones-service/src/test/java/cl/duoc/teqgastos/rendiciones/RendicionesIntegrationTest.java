package cl.duoc.teqgastos.rendiciones;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.CambioEstadoCmd;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.CatalogosFormularioPayload;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.EditarRendicionCmd;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.GastoPayload;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.NuevaRendicionCmd;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.OpcionCatalogoPayload;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.RendicionPayload;
import cl.duoc.teqgastos.rendiciones.service.TeqRendicionManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:rendiciones_test;DB_CLOSE_DELAY=-1")
class RendicionesIntegrationTest {

    @Autowired
    private TeqRendicionManager manager;

    @Test
    void cicloCrudCompletoDeCarpetaYBoletasEnBaseDeDatosH2() {
        RendicionPayload creada = manager.registrarCarpeta(new NuevaRendicionCmd(
                1, "Carlos Muñoz", "CC-104", "FONDO_POR_RENDIR",
                System.currentTimeMillis(), 0.0, "BORRADOR", List.of()
        ));
        assertTrue(creada.id() > 0);
        assertEquals("SRV-REND-" + creada.id(), creada.remoteId());

        GastoPayload boleta = manager.anexarBoleta(creada.id(), new GastoPayload(
                null, creada.id(), "76.123.456-7", "88901", System.currentTimeMillis(),
                "ALIMENTACION", "CLP", 12500.0, 12500.0,
                "content://boleta.jpg", -36.8270, -73.0503, "Centro, Concepción", false
        )).orElseThrow();
        assertEquals(12500.0, manager.buscarDetalle(creada.id()).orElseThrow().montoTotalClp());

        RendicionPayload editada = manager.editarCabecera(creada.id(),
                new EditarRendicionCmd("CC-208 · Soporte Biomédico", "TARJETA_CORPORATIVA", null, null)
        ).orElseThrow();
        assertEquals("CC-208 · Soporte Biomédico", editada.centroCosto());

        RendicionPayload aprobada = manager.transicionarEstado(creada.id(),
                new CambioEstadoCmd("APROBADA", "Conforme a política TEQMED", null)
        ).orElseThrow();
        assertEquals("APROBADA", aprobada.estado());

        assertTrue(manager.quitarBoleta(creada.id(), boleta.id()));
        assertEquals(0.0, manager.buscarDetalle(creada.id()).orElseThrow().montoTotalClp());

        assertTrue(manager.borrarCarpeta(creada.id()));
        assertFalse(manager.buscarDetalle(creada.id()).isPresent());
    }

    @Test
    void catalogosComboBoxSePersistenYConsultanDesdeBaseDeDatosH2() {
        CatalogosFormularioPayload inicial = manager.consultarCatalogosFormulario();
        assertFalse(inicial.centrosCosto().isEmpty());
        assertFalse(inicial.mediosPago().isEmpty());
        assertFalse(inicial.categoriasGasto().isEmpty());
        assertFalse(inicial.monedas().isEmpty());
        assertFalse(inicial.motivosRevision().isEmpty());

        OpcionCatalogoPayload nueva = manager.registrarOpcionCatalogo(new OpcionCatalogoPayload(
                null, "CENTRO_COSTO", "CC-999 · UCI Tomografía", "CC-999 · UCI Tomografía", null, "Alta Complejidad", 10
        ));
        assertTrue(nueva.id() > 0);
        assertTrue(manager.consultarCatalogosFormulario().centrosCosto().stream()
                .anyMatch(c -> "CC-999 · UCI Tomografía".equals(c.codigo())));

        assertTrue(manager.eliminarOpcionCatalogo(nueva.id()));
    }
}
