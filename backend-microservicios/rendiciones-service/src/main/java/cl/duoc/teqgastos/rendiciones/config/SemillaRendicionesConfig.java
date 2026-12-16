package cl.duoc.teqgastos.rendiciones.config;

import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.GastoPayload;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.NuevaRendicionCmd;
import cl.duoc.teqgastos.rendiciones.entity.CatalogoOpcionJpaEntity;
import cl.duoc.teqgastos.rendiciones.repository.CatalogoOpcionRepository;
import cl.duoc.teqgastos.rendiciones.repository.RendicionRepository;
import cl.duoc.teqgastos.rendiciones.service.TeqRendicionManager;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SemillaRendicionesConfig {

    @Bean
    CommandLineRunner poblarDatosInicialesBiobio(
            RendicionRepository repo,
            CatalogoOpcionRepository catalogoRepo,
            TeqRendicionManager manager
    ) {
        return args -> {
            if (catalogoRepo.count() == 0) {
                catalogoRepo.saveAll(List.of(
                        new CatalogoOpcionJpaEntity("CENTRO_COSTO", "CC-104 · Operaciones Concepción", "CC-104 · Operaciones Concepción", null, "Sede Central Biobío", 1),
                        new CatalogoOpcionJpaEntity("CENTRO_COSTO", "CC-MANT-CLINICO-01 · Hospital Regional", "CC-MANT-CLINICO-01 · Hospital Regional", null, "Soporte Imagenología", 2),
                        new CatalogoOpcionJpaEntity("CENTRO_COSTO", "CC-208 · Soporte Biomédico Sur", "CC-208 · Soporte Biomédico Sur", null, "Terreno Los Ángeles / Chillán", 3),
                        new CatalogoOpcionJpaEntity("CENTRO_COSTO", "CC-310 · Clínica Biobío Urgencias", "CC-310 · Clínica Biobío Urgencias", null, "Guardia Biomédica 24/7", 4),

                        new CatalogoOpcionJpaEntity("MEDIO_PAGO", "FONDO_POR_RENDIR", "Fondo por Rendir", null, "Asignación anticipada técnico", 1),
                        new CatalogoOpcionJpaEntity("MEDIO_PAGO", "TARJETA_CORPORATIVA", "Tarjeta Corporativa", null, "Cargo directo TEQMED SPA", 2),
                        new CatalogoOpcionJpaEntity("MEDIO_PAGO", "DINERO_PROPIO", "Dinero Propio (Reembolso)", null, "Reembolso vía nómina ERP", 3),
                        new CatalogoOpcionJpaEntity("MEDIO_PAGO", "TRANSFERENCIA_URGENCIA", "Transferencia Directa Terreno", null, "Autorización inmediata Jefatura", 4),

                        new CatalogoOpcionJpaEntity("CATEGORIA_GASTO", "ALIMENTACION", "Alimentación", 15000.0, "$15.000/día", 1),
                        new CatalogoOpcionJpaEntity("CATEGORIA_GASTO", "ALOJAMIENTO", "Alojamiento", 65000.0, "$65.000/noche", 2),
                        new CatalogoOpcionJpaEntity("CATEGORIA_GASTO", "COMBUSTIBLE", "Combustible", 60000.0, "$60.000/carga", 3),
                        new CatalogoOpcionJpaEntity("CATEGORIA_GASTO", "PEAJE_ESTACIONAMIENTO", "Peaje / Estac.", 25000.0, "$25.000/evento", 4),
                        new CatalogoOpcionJpaEntity("CATEGORIA_GASTO", "INSUMOS", "Insumos", 50000.0, "$50.000/compra", 5),

                        new CatalogoOpcionJpaEntity("MONEDA", "CLP", "CLP", null, "Peso Chileno", 1),
                        new CatalogoOpcionJpaEntity("MONEDA", "UF", "UF", null, "Unidad de Fomento (mindicador.cl)", 2),
                        new CatalogoOpcionJpaEntity("MONEDA", "USD", "USD", null, "Dólar Observado (mindicador.cl)", 3),

                        new CatalogoOpcionJpaEntity("MOTIVO_REVISION", "COMPROBANTE_ILEGIBLE", "Comprobante fotográfico ilegible o borroso", null, "Solicitar nueva fotografía", 1),
                        new CatalogoOpcionJpaEntity("MOTIVO_REVISION", "SUPERA_TOPE", "Monto excede tope corporativo autorizado por TEQMED SPA", null, "Requiere ajuste o rechazo", 2),
                        new CatalogoOpcionJpaEntity("MOTIVO_REVISION", "FALTA_OT_CLINICA", "Falta indicar número de Orden de Trabajo clínica", null, "Observación subsanable", 3),
                        new CatalogoOpcionJpaEntity("MOTIVO_REVISION", "FOLIO_NO_COINCIDE", "RUT o folio ingresado no coincide con boleta adjunta", null, "Corregir datos tributarios", 4)
                ));
            }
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
