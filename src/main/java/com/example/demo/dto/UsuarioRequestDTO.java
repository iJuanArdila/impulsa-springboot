package com.example.demo.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UsuarioRequestDTO(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 255, message = "El nombre admite máximo 255 caracteres") String nombre,
        @NotBlank(message = "El email es obligatorio") @Email(message = "El email no es válido")
        @Size(max = 255, message = "El email admite máximo 255 caracteres") String email,
        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres") String password
) {
}
