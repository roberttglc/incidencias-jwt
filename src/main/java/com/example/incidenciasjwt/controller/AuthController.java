package com.example.incidenciasjwt.controller;

import com.example.incidenciasjwt.dto.AuthResponse;
import com.example.incidenciasjwt.dto.LoginRequest;
import com.example.incidenciasjwt.dto.RegistroRequest;
import com.example.incidenciasjwt.dto.UsuarioResponse;
import com.example.incidenciasjwt.model.Rol;
import com.example.incidenciasjwt.model.Usuario;
import com.example.incidenciasjwt.repository.UsuarioRepository;
import com.example.incidenciasjwt.security.JwtService;
import com.example.incidenciasjwt.security.UsuarioPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @PostMapping("/registro")
    public ResponseEntity<UsuarioResponse> registro(@Valid @RequestBody RegistroRequest request) {
        if (usuarioRepository.existsByUsername(request.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El nombre de usuario ya está en uso");
        }

        Usuario nuevo = new Usuario(
                request.username(),
                request.nombre(),
                passwordEncoder.encode(request.password()),
                Rol.ROLE_USER
        );

        Usuario guardado = usuarioRepository.save(nuevo);
        return ResponseEntity.status(HttpStatus.CREATED).body(UsuarioResponse.fromEntity(guardado));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password())
        );

        UsuarioPrincipal principal = (UsuarioPrincipal) auth.getPrincipal();
        String token = jwtService.generarToken(principal);

        return ResponseEntity.ok(new AuthResponse(
                token,
                principal.getId(),
                principal.getUsername(),
                principal.getNombre(),
                principal.getRol().name()
        ));
    }
}
