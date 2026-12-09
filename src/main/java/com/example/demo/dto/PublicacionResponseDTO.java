package com.example.demo.dto;

import com.example.demo.entity.EstadoPublicacion;
import com.example.demo.entity.ObjetivoMarketing;

import java.time.LocalDate;

public record PublicacionResponseDTO(
        Long id,
        LocalDate fechaPrevista,
        String formato,
        ObjetivoMarketing objetivo,
        EstadoPublicacion estado,
        Long negocioId
) {
}
