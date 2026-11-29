package cl.duoc.teqgastos.auth.service;

import cl.duoc.teqgastos.auth.dto.AuthDtos.CrearUsuarioRequestDto;
import cl.duoc.teqgastos.auth.dto.AuthDtos.LoginRequestDto;
import cl.duoc.teqgastos.auth.dto.AuthDtos.LoginResponseDto;
import cl.duoc.teqgastos.auth.dto.AuthDtos.UsuarioDto;
import cl.duoc.teqgastos.auth.entity.UsuarioEntity;
import cl.duoc.teqgastos.auth.repository.UsuarioRepository;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;

    public AuthService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    public Optional<LoginResponseDto> autenticar(LoginRequestDto request) {
        if (request == null || request.email() == null || request.password() == null) {
            return Optional.empty();
        }
        return usuarioRepository.findByEmailIgnoreCase(request.email().trim())
                .filter(u -> u.getPassword().equals(request.password()))
                .map(u -> {
                    String token = generarTokenJwtSimulado(u);
                    return new LoginResponseDto(token, "Bearer", 7200L, toDto(u));
                });
    }

    public List<UsuarioDto> listarUsuarios() {
        return usuarioRepository.findAll().stream().map(this::toDto).toList();
    }

    public Optional<UsuarioDto> obtenerPorId(Integer id) {
        return usuarioRepository.findById(id).map(this::toDto);
    }

    public UsuarioDto crearUsuario(CrearUsuarioRequestDto req) {
        UsuarioEntity entity = new UsuarioEntity(
                null,
                req.nombre(),
                req.email().trim().toLowerCase(),
                req.password(),
                req.rol().trim().toUpperCase(),
                req.centroCostoAutorizado()
        );
        return toDto(usuarioRepository.save(entity));
    }

    private UsuarioDto toDto(UsuarioEntity entity) {
        return new UsuarioDto(
                entity.getId(),
                entity.getNombre(),
                entity.getEmail(),
                entity.getRol(),
                entity.getCentroCostoAutorizado()
        );
    }

    private String generarTokenJwtSimulado(UsuarioEntity u) {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payloadJson = String.format(
                "{\"sub\":\"%s\",\"uid\":%d,\"rol\":\"%s\",\"iat\":%d}",
                u.getEmail(), u.getId(), u.getRol(), System.currentTimeMillis() / 1000L
        );
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        return header + "." + payload + ".teqmed_springboot_sig";
    }
}
