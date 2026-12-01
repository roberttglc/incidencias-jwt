package com.example.incidenciasjwt.service;

import com.example.incidenciasjwt.dto.CrearIncidenciaRequest;
import com.example.incidenciasjwt.dto.IncidenciaResponse;
import com.example.incidenciasjwt.model.EstadoIncidencia;
import com.example.incidenciasjwt.model.Incidencia;
import com.example.incidenciasjwt.model.Rol;
import com.example.incidenciasjwt.model.Usuario;
import com.example.incidenciasjwt.repository.IncidenciaRepository;
import com.example.incidenciasjwt.repository.UsuarioRepository;
import com.example.incidenciasjwt.security.UsuarioPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class IncidenciaService {

    private final IncidenciaRepository incidenciaRepository;
    private final UsuarioRepository usuarioRepository;

    @Transactional
    public IncidenciaResponse crear(CrearIncidenciaRequest request, UsuarioPrincipal principal) {
        Usuario autor = usuarioRepository.findById(principal.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario autor no encontrado"));

        Incidencia incidencia = new Incidencia();
        incidencia.setTitulo(request.titulo());
        incidencia.setDescripcion(request.descripcion());
        incidencia.setEstado(EstadoIncidencia.ABIERTA);
        incidencia.setAutor(autor);

        return IncidenciaResponse.fromEntity(incidenciaRepository.save(incidencia));
    }

    @Transactional(readOnly = true)
    public List<IncidenciaResponse> listar(UsuarioPrincipal principal) {
        List<Incidencia> incidencias;
        if (principal.getRol() == Rol.ROLE_USER) {
            incidencias = incidenciaRepository.findByAutorIdOrderByFechaCreacionDesc(principal.getId());
        } else {
            incidencias = incidenciaRepository.findAllByOrderByFechaCreacionDesc();
        }
        return incidencias.stream().map(IncidenciaResponse::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public IncidenciaResponse obtenerPorId(Long id, UsuarioPrincipal principal) {
        Incidencia incidencia = incidenciaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incidencia no encontrada"));

        if (principal.getRol() == Rol.ROLE_USER
                && !incidencia.getAutor().getId().equals(principal.getId())) {
            throw new AccessDeniedException("No tienes permiso para consultar incidencias de otro usuario");
        }

        return IncidenciaResponse.fromEntity(incidencia);
    }

    @Transactional
    public IncidenciaResponse cambiarEstado(Long id, String estadoTexto) {
        EstadoIncidencia nuevoEstado;
        try {
            nuevoEstado = EstadoIncidencia.valueOf(estadoTexto.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Estado no válido. Valores admitidos: ABIERTA, EN_PROCESO, RESUELTA"
            );
        }

        Incidencia incidencia = incidenciaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incidencia no encontrada"));

        incidencia.setEstado(nuevoEstado);
        return IncidenciaResponse.fromEntity(incidenciaRepository.save(incidencia));
    }

    @Transactional
    public void eliminar(Long id) {
        if (!incidenciaRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Incidencia no encontrada");
        }
        incidenciaRepository.deleteById(id);
    }
}
