package com.example.demo.dto;

import java.time.LocalDate;
import java.util.List;

// Resumen de las métricas de un negocio en un periodo (desde/hasta en null = sin límite)
public record EstadisticasNegocioDTO(
        Long negocioId,
        String negocio,
        LocalDate desde,
        LocalDate hasta,
        int publicaciones,
        int publicacionesConMetricas,
        long alcanceTotal,
        long interaccionesTotal,
        long mensajesTotal,
        long ventasTotal,
        Double tasaInteraccionPromedio,
        Double tasaConversionPromedio,
        AnalisisPublicacionDTO mejorPublicacion,
        List<RendimientoFormatoDTO> porFormato,
        List<String> recomendaciones
) {
}
