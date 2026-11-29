package cl.duoc.teqgastos.erp;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:erp_test;DB_CLOSE_DELAY=-1",
        "teqgastos.rendiciones.base-url=http://localhost:19999"
})
class FinanzasErpServiceTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void exportarLoteErpPersisteRegistroYRetornaConfirmacion() throws Exception {
        mockMvc.perform(post("/api/v1/finanzas/erp/exportar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo_pago_erp\":\"PAG-2026-0041\",\"rendicion_ids\":[4],\"monto_total_clp\":18500.0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado_erp").value("PROCESADO_OK"))
                .andExpect(jsonPath("$.cantidad_procesada").value(1));
    }
}
