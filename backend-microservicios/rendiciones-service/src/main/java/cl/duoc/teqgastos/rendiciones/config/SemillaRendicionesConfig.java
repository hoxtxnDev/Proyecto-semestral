package cl.duoc.teqgastos.rendiciones.config;

import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.GastoPayload;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.NuevaRendicionCmd;
import cl.duoc.teqgastos.rendiciones.repository.RendicionRepository;
import cl.duoc.teqgastos.rendiciones.service.TeqRendicionManager;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SemillaRendicionesConfig {

    @Bean
    CommandLineRunner poblarDatosInicialesBiobio(RendicionRepository repo, TeqRendicionManager manager) {
        return args -> {
            if (repo.count() > 0) return;
            long ahora = System.currentTimeMillis();

            manager.registrarCarpeta(new NuevaRendicionCmd(
                    1, "Camila Torres", "CC-104 · Operaciones Norte", "FONDO_POR_RENDIR",
                    ahora - 36_000_000L, 14990.0, "PENDIENTE_JEFATURA",
                    List.of(new GastoPayload(null, null, "17.982.341-2", "008321", ahora - 36_000_000L,
                            "ALIMENTACION", "CLP", 14990.0, 14990.0,
                            "content://teqgastos/boletas/IMG_3841.jpg", -36.8270, -73.0503,
                            "Av. Bernardo O'Higgins, Concepción", false))
            ));

            manager.registrarCarpeta(new NuevaRendicionCmd(
                    1, "Diego Soto", "CC-104 · Operaciones Norte", "TARJETA_CORPORATIVA",
                    ahora - 72_000_000L, 58700.0, "PENDIENTE_JEFATURA",
                    List.of(new GastoPayload(null, null, "16.440.828-6", "114209", ahora - 72_000_000L,
                            "COMBUSTIBLE", "CLP", 58700.0, 58700.0,
                            "content://teqgastos/boletas/IMG_3842.jpg", -36.7952, -73.0631,
                            "Autopista Concepción - Talcahuano", false))
            ));

            manager.registrarCarpeta(new NuevaRendicionCmd(
                    1, "Martín Rojas", "CC-MANT-CLINICO-01", "FONDO_POR_RENDIR",
                    ahora - 86_400_000L, 65000.0, "PENDIENTE_JEFATURA",
                    List.of(new GastoPayload(null, null, "18.223.901-4", "003118", ahora - 86_400_000L,
                            "ALOJAMIENTO", "CLP", 65000.0, 65000.0,
                            "content://teqgastos/boletas/IMG_3843.jpg", -36.8260, -73.0445,
                            "Barros Arana, Concepción", false))
            ));

            manager.registrarCarpeta(new NuevaRendicionCmd(
                    1, "Paula Díaz", "CC-104 · Operaciones Norte", "DINERO_PROPIO",
                    ahora - 120_000_000L, 18500.0, "APROBADA",
                    List.of(new GastoPayload(null, null, "19.118.220-1", "006742", ahora - 120_000_000L,
                            "PEAJE_ESTACIONAMIENTO", "CLP", 18500.0, 18500.0,
                            "content://teqgastos/boletas/IMG_3844.jpg", -36.8270, -73.0503,
                            "Ruta del Itata, Región del Biobío", true))
            ));
        };
    }
}
