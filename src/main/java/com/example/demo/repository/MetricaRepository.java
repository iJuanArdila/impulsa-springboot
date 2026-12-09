package com.example.demo.repository;

import com.example.demo.entity.Metrica;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MetricaRepository extends JpaRepository<Metrica, Long> {

    // Recorre la relación metrica -> publicacion -> negocio: todas las métricas de un negocio
    List<Metrica> findByPublicacionNegocioId(Long negocioId);

    List<Metrica> findByPublicacionNegocioUsuarioId(Long usuarioId);

    Optional<Metrica> findByIdAndPublicacionNegocioUsuarioId(Long id, Long usuarioId);

    boolean existsByPublicacionId(Long publicacionId);
}
