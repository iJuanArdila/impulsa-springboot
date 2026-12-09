package com.example.demo.repository;

import com.example.demo.entity.Publicacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PublicacionRepository extends JpaRepository<Publicacion, Long> {

    List<Publicacion> findByNegocioIdOrderByFechaPrevistaDesc(Long negocioId);

    List<Publicacion> findByNegocioUsuarioId(Long usuarioId);

    Optional<Publicacion> findByIdAndNegocioUsuarioId(Long id, Long usuarioId);
}
