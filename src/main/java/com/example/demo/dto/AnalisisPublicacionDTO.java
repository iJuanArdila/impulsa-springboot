package com.example.demo.dto;

import com.example.demo.entity.EstadoPublicacion;

import java.time.LocalDate;
import java.util.List;

// Resultado del análisis de una publicación. Los valores de métricas y tasas son null si aún no tiene métricas.
public record AnalisisPublicacionDTO(
        Long publicacionId,
        LocalDate fechaPrevista,
        String formato,
        String objetivo,
        EstadoPublicacion estado,
        int mediciones,
        Integer alcance,
        Integer interacciones,
        Integer mensajesRecibidos,
        Integer ventas,
        Double tasaInteraccion,
        Double tasaMensajes,
        Double tasaConversion,
        String rendimiento,
        List<String> recomendaciones
) {
}
