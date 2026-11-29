package cl.duoc.teqgastos.teqruta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import cl.duoc.teqgastos.teqruta.TeqRutaServiceApplication.TrasladoRepo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:teqruta_test;DB_CLOSE_DELAY=-1")
class TeqRutaServiceTest {

    @Autowired
    private TrasladoRepo repo;

    @Test
    void semillasDeTrasladosBiobioSeCarganEnH2() {
        var lista = repo.findAll();
        assertFalse(lista.isEmpty());
        assertEquals(4800.0, lista.get(0).getPeajeClp());
        assertEquals(22500.0, lista.get(0).getCombustibleClp());
    }
}
