package cl.duoc.teqgastos.auth.controller;

import cl.duoc.teqgastos.auth.dto.AuthDtos.CrearUsuarioRequestDto;
import cl.duoc.teqgastos.auth.dto.AuthDtos.ErrorResponseDto;
import cl.duoc.teqgastos.auth.dto.AuthDtos.LoginRequestDto;
import cl.duoc.teqgastos.auth.dto.AuthDtos.UsuarioDto;
import cl.duoc.teqgastos.auth.service.AuthService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "service", "auth-service",
                "version", "1.0.0",
                "mode", "SPRING_BOOT",
                "timestamp", System.currentTimeMillis()
        );
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequestDto request) {
        return authService.autenticar(request)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponseDto("UNAUTHORIZED", "Credenciales corporativas inválidas")));
    }

    @GetMapping("/usuarios")
    public List<UsuarioDto> listarUsuarios() {
        return authService.listarUsuarios();
    }

    @GetMapping("/usuarios/{id}")
    public ResponseEntity<?> obtenerUsuario(@PathVariable Integer id) {
        return authService.obtenerPorId(id)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(new ErrorResponseDto("NOT_FOUND", "Usuario no encontrado")));
    }

    @PostMapping("/usuarios")
    public ResponseEntity<UsuarioDto> crearUsuario(@RequestBody CrearUsuarioRequestDto req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.crearUsuario(req));
    }
}
