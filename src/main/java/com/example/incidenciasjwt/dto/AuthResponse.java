package com.example.incidenciasjwt.dto;

public record AuthResponse(
        String token,
        Long id,
        String username,
        String nombre,
        String rol
) {
}
