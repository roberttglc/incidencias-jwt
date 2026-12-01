package com.example.incidenciasjwt.dto;

import com.example.incidenciasjwt.model.Usuario;

public record UsuarioResponse(
        Long id,
        String username,
        String nombre,
        String rol
) {
    public static UsuarioResponse fromEntity(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getUsername(),
                usuario.getNombre(),
                usuario.getRol().name()
        );
    }
}
