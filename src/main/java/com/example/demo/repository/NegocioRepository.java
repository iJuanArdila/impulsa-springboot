package com.example.demo.repository;

import com.example.demo.entity.Negocio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NegocioRepository extends JpaRepository<Negocio, Long> {

    List<Negocio> findByUsuarioId(Long usuarioId);

    // Vacío si el negocio no existe o es de otro usuario
    Optional<Negocio> findByIdAndUsuarioId(Long id, Long usuarioId);
}
