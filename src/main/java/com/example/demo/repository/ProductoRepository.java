package com.example.demo.repository;

import com.example.demo.entity.Producto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    // Recorre producto -> negocio -> usuario: solo los productos de los negocios del usuario
    List<Producto> findByNegocioUsuarioId(Long usuarioId);

    Optional<Producto> findByIdAndNegocioUsuarioId(Long id, Long usuarioId);
}
