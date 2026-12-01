package com.example.incidenciasjwt.repository;

import com.example.incidenciasjwt.model.Incidencia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IncidenciaRepository extends JpaRepository<Incidencia, Long> {
    List<Incidencia> findByAutorIdOrderByFechaCreacionDesc(Long autorId);
    List<Incidencia> findAllByOrderByFechaCreacionDesc();
}
