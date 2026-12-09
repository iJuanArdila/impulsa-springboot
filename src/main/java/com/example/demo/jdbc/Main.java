package com.example.demo.jdbc;

import com.example.demo.dto.NegocioRequestDTO;
import com.example.demo.dto.NegocioResponseDTO;

import java.sql.SQLException;

public class Main {
    public static void main(String[] args) {
        NegocioJdbcService service = new NegocioJdbcService();
        try {
            NegocioResponseDTO negocio = service.crear(
                    new NegocioRequestDTO("Café Central", "Cafetería", "Café de especialidad", "3001234567"),
                    service.primerUsuarioId());
            System.out.println("Negocio creado: " + negocio);
        } catch (SQLException e) {
            e.printStackTrace();
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
        }
    }
}
