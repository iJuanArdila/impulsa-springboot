package com.example.demo.dto;

import com.example.demo.entity.EstadoPublicacion;
import com.example.demo.entity.ObjetivoMarketing;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PublicacionRequestDTO(
        @NotNull(message = "La fechaPrevista es obligatoria") LocalDate fechaPrevista,
        @NotBlank(message = "El formato es obligatorio")
        @Size(max = 255, message = "El formato admite máximo 255 caracteres") String formato,
        @NotNull(message = "El objetivo es obligatorio (AUMENTAR_CONSULTAS, PROMOCIONAR_PRODUCTOS, MEJORAR_INTERACCION o INCREMENTAR_VENTAS)")
        ObjetivoMarketing objetivo,
        @NotNull(message = "El estado es obligatorio (BORRADOR, PROGRAMADA o PUBLICADA)") EstadoPublicacion estado,
        @NotNull(message = "El negocioId es obligatorio") Long negocioId
) {
}
