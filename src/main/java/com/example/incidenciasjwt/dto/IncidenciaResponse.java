package com.example.incidenciasjwt.dto;

import com.example.incidenciasjwt.model.EstadoIncidencia;
import com.example.incidenciasjwt.model.Incidencia;

import java.time.LocalDateTime;

public record IncidenciaResponse(
        Long id,
        String titulo,
        String descripcion,
        LocalDateTime fechaCreacion,
        EstadoIncidencia estado,
        Long autorId,
        String autorUsername,
        String autorNombre
) {
    public static IncidenciaResponse fromEntity(Incidencia incidencia) {
        return new IncidenciaResponse(
                incidencia.getId(),
                incidencia.getTitulo(),
                incidencia.getDescripcion(),
                incidencia.getFechaCreacion(),
                incidencia.getEstado(),
                incidencia.getAutor().getId(),
                incidencia.getAutor().getUsername(),
                incidencia.getAutor().getNombre()
        );
    }
}
