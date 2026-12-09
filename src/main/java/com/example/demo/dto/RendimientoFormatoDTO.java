package com.example.demo.dto;

public record RendimientoFormatoDTO(
        String formato,
        int publicaciones,
        Double tasaInteraccionPromedio,
        long ventas
) {
}
