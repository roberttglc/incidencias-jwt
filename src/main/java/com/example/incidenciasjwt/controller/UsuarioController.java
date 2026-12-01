package com.example.incidenciasjwt.controller;

import com.example.incidenciasjwt.dto.CambiarRolRequest;
import com.example.incidenciasjwt.dto.UsuarioResponse;
import com.example.incidenciasjwt.model.Rol;
import com.example.incidenciasjwt.model.Usuario;
import com.example.incidenciasjwt.repository.UsuarioRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/usuarios")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioRepository usuarioRepository;

    @GetMapping
    public ResponseEntity<List<UsuarioResponse>> listar() {
        List<UsuarioResponse> usuarios = usuarioRepository.findAll()
                .stream()
                .map(UsuarioResponse::fromEntity)
                .toList();
        return ResponseEntity.ok(usuarios);
    }

    @PatchMapping("/{id}/rol")
    public ResponseEntity<UsuarioResponse> cambiarRol(
            @PathVariable Long id,
            @Valid @RequestBody CambiarRolRequest request) {

        Rol nuevoRol;
        try {
            nuevoRol = Rol.valueOf(request.rol().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Rol no válido. Valores admitidos: ROLE_USER, ROLE_TECNICO, ROLE_ADMIN"
            );
        }

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));

        usuario.setRol(nuevoRol);
        Usuario actualizado = usuarioRepository.save(usuario);
        return ResponseEntity.ok(UsuarioResponse.fromEntity(actualizado));
    }
}
