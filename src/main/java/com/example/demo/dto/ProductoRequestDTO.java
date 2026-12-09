package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProductoRequestDTO(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 255, message = "El nombre admite máximo 255 caracteres") String nombre,
        @Size(max = 1000, message = "La descripción admite máximo 1000 caracteres") String descripcion,
        @NotNull(message = "El negocioId es obligatorio") Long negocioId
) {
}
