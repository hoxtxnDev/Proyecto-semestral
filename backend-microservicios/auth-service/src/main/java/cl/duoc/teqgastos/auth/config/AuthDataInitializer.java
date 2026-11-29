package cl.duoc.teqgastos.auth.config;

import cl.duoc.teqgastos.auth.entity.UsuarioEntity;
import cl.duoc.teqgastos.auth.repository.UsuarioRepository;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AuthDataInitializer {

    @Bean
    CommandLineRunner seedUsuarios(UsuarioRepository repository) {
        return args -> {
            if (repository.count() == 0) {
                repository.saveAll(List.of(
                        new UsuarioEntity(null, "Carlos Muñoz (Técnico Terreno)", "tecnico@teqmed.cl", "123456", "TECNICO", "CC-MANT-CLINICO-01"),
                        new UsuarioEntity(null, "Andrea Soto (Jefatura Técnica)", "jefatura@teqmed.cl", "123456", "JEFATURA", "CC-MANT-CLINICO-01"),
                        new UsuarioEntity(null, "Roberto Gómez (Analista Finanzas)", "finanzas@teqmed.cl", "123456", "FINANZAS", "CC-CORPORATIVO-ALL")
                ));
            }
        };
    }
}
