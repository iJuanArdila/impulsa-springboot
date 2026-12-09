package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NegocioRequestDTO(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 255, message = "El nombre admite máximo 255 caracteres") String nombre,
        @NotBlank(message = "La categoría es obligatoria")
        @Size(max = 255, message = "La categoría admite máximo 255 caracteres") String categoria,
        @Size(max = 1000, message = "La descripción admite máximo 1000 caracteres") String descripcion,
        @Size(max = 255, message = "Los datos de contacto admiten máximo 255 caracteres") String datosContacto
) {
}
