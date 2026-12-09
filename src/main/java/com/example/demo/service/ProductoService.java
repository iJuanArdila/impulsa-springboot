package com.example.demo.service;

import com.example.demo.dto.ProductoRequestDTO;
import com.example.demo.dto.ProductoResponseDTO;
import com.example.demo.entity.Producto;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.repository.NegocioRepository;
import com.example.demo.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final NegocioRepository negocioRepository;

    @Transactional(readOnly = true)
    public List<ProductoResponseDTO> listar(Long usuarioId) {
        return productoRepository.findByNegocioUsuarioId(usuarioId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public Optional<ProductoResponseDTO> buscarPorId(Long id, Long usuarioId) {
        return productoRepository.findByIdAndNegocioUsuarioId(id, usuarioId).map(this::toResponse);
    }

    @Transactional
    public ProductoResponseDTO crear(ProductoRequestDTO dto, Long usuarioId) {
        Producto producto = new Producto();
        aplicar(producto, dto, usuarioId);
        return toResponse(productoRepository.save(producto));
    }

    @Transactional
    public Optional<ProductoResponseDTO> actualizar(Long id, ProductoRequestDTO dto, Long usuarioId) {
        return productoRepository.findByIdAndNegocioUsuarioId(id, usuarioId).map(producto -> {
            aplicar(producto, dto, usuarioId);
            return toResponse(productoRepository.save(producto));
        });
    }

    @Transactional
    public boolean eliminar(Long id, Long usuarioId) {
        if (productoRepository.findByIdAndNegocioUsuarioId(id, usuarioId).isEmpty()) {
            return false;
        }
        productoRepository.deleteById(id);
        return true;
    }

    // El negocio o la publicación indicados deben ser del usuario; si no, responde 404 como si no existieran
    private void aplicar(Producto producto, ProductoRequestDTO dto, Long usuarioId) {
        producto.setNombre(dto.nombre());
        producto.setDescripcion(dto.descripcion());
        producto.setNegocio(negocioRepository.findByIdAndUsuarioId(dto.negocioId(), usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Negocio", dto.negocioId())));
    }

    private ProductoResponseDTO toResponse(Producto p) {
        return new ProductoResponseDTO(p.getId(), p.getNombre(), p.getDescripcion(), p.getNegocio().getId());
    }
}
