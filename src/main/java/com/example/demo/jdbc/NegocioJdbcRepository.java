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

    // Desde que cada negocio tiene dueño, usuario_id es obligatorio (llave foránea a usuario)
    public long save(NegocioRequestDTO dto, long usuarioId) throws SQLException {
        String sql = "INSERT INTO negocio (nombre, categoria, descripcion, datos_contacto, usuario_id) VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, dto.nombre());
            statement.setString(2, dto.categoria());
            statement.setString(3, dto.descripcion());
            statement.setString(4, dto.datosContacto());
            statement.setLong(5, usuarioId);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    // Id del primer usuario registrado, para que Main tenga un dueño válido
    public Optional<Long> primerUsuarioId() throws SQLException {
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT MIN(id) FROM usuario");
             ResultSet rs = statement.executeQuery()) {
            rs.next();
            long id = rs.getLong(1);
            return rs.wasNull() ? Optional.empty() : Optional.of(id);
        }
    }
}
