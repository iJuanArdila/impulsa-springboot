package com.example.demo.jdbc;

import com.example.demo.dto.NegocioRequestDTO;
import com.example.demo.dto.NegocioResponseDTO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

public class NegocioJdbcRepository {

    public Optional<NegocioResponseDTO> findById(long id) throws SQLException {
        String sql = "SELECT id, nombre, categoria, descripcion, datos_contacto FROM negocio WHERE id = ?";
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new NegocioResponseDTO(
                            rs.getLong("id"),
                            rs.getString("nombre"),
                            rs.getString("categoria"),
                            rs.getString("descripcion"),
                            rs.getString("datos_contacto")));
                }
                return Optional.empty();
            }
        }
    }

    public long save(NegocioRequestDTO dto) throws SQLException {
        String sql = "INSERT INTO negocio (nombre, categoria, descripcion, datos_contacto) VALUES (?, ?, ?, ?)";
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, dto.nombre());
            statement.setString(2, dto.categoria());
            statement.setString(3, dto.descripcion());
            statement.setString(4, dto.datosContacto());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }
}
