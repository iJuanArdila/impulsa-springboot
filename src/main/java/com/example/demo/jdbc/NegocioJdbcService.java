package com.example.demo.jdbc;

import com.example.demo.dto.NegocioRequestDTO;
import com.example.demo.dto.NegocioResponseDTO;
import com.example.demo.exception.ResourceNotFoundException;

import java.sql.SQLException;

public class NegocioJdbcService {
    private final NegocioJdbcRepository repository = new NegocioJdbcRepository();

    public NegocioResponseDTO buscarPorId(long id) throws SQLException {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Negocio", id));
    }

    public NegocioResponseDTO crear(NegocioRequestDTO dto, long usuarioId) throws SQLException {
        if (isBlank(dto.nombre()) || isBlank(dto.categoria())) {
            throw new IllegalArgumentException("El nombre y la categoría son obligatorios");
        }
        return buscarPorId(repository.save(dto, usuarioId));
    }

    public long primerUsuarioId() throws SQLException {
        return repository.primerUsuarioId()
                .orElseThrow(() -> new IllegalArgumentException("Primero registra un usuario: cada negocio necesita un dueño"));
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
