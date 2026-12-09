package com.example.demo.controller;

import com.example.demo.config.Sesion;
import com.example.demo.dto.AnalisisPublicacionDTO;
import com.example.demo.dto.CriterioComparacion;
import com.example.demo.dto.EstadisticasNegocioDTO;
import com.example.demo.service.AnalisisService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Análisis", description = "Estadísticas, comparación, historial y recomendaciones generadas con reglas predefinidas")
public class AnalisisController {

    private final AnalisisService analisisService;

    @Operation(summary = "Analizar una publicación",
            description = "Calcula sus tasas (interacción, mensajes, conversión), su rendimiento y recomendaciones, "
                    + "comparándola con el resto de publicaciones del negocio.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Análisis generado"),
            @ApiResponse(responseCode = "404", description = "Publicación no encontrada")
    })
    @GetMapping("/publicaciones/{id}/analisis")
    public ResponseEntity<AnalisisPublicacionDTO> analizarPublicacion(
            @Parameter(description = "Id de la publicación") @PathVariable Long id,
            @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return analisisService.analizarPublicacion(id, usuarioId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Estadísticas de un negocio",
            description = "Totales y promedios de las métricas en el periodo, rendimiento por formato, "
                    + "mejor publicación y recomendaciones generales.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Estadísticas generadas"),
            @ApiResponse(responseCode = "400", description = "Periodo inválido"),
            @ApiResponse(responseCode = "404", description = "Negocio no encontrado")
    })
    @GetMapping("/negocios/{id}/estadisticas")
    public ResponseEntity<EstadisticasNegocioDTO> estadisticas(
            @Parameter(description = "Id del negocio") @PathVariable Long id,
            @RequestHeader(Sesion.USUARIO) Long usuarioId,
            @Parameter(description = "Desde (yyyy-MM-dd), opcional") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @Parameter(description = "Hasta (yyyy-MM-dd), opcional") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return ResponseEntity.ok(analisisService.estadisticas(id, usuarioId, desde, hasta));
    }

    @Operation(summary = "Comparar publicaciones",
            description = "Publicaciones con métricas ordenadas de mejor a peor según el criterio elegido.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Ranking de publicaciones"),
            @ApiResponse(responseCode = "400", description = "Criterio o periodo inválido"),
            @ApiResponse(responseCode = "404", description = "Negocio no encontrado")
    })
    @GetMapping("/negocios/{id}/comparacion")
    public ResponseEntity<List<AnalisisPublicacionDTO>> comparar(
            @Parameter(description = "Id del negocio") @PathVariable Long id,
            @RequestHeader(Sesion.USUARIO) Long usuarioId,
            @Parameter(description = "Métrica para ordenar") @RequestParam(defaultValue = "TASA_INTERACCION")
            CriterioComparacion criterio,
            @Parameter(description = "Desde (yyyy-MM-dd), opcional") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @Parameter(description = "Hasta (yyyy-MM-dd), opcional") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return ResponseEntity.ok(analisisService.comparar(id, usuarioId, criterio, desde, hasta));
    }

    @Operation(summary = "Historial de resultados",
            description = "Todas las publicaciones del periodo (más recientes primero) con sus métricas y recomendaciones.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Historial"),
            @ApiResponse(responseCode = "400", description = "Periodo inválido"),
            @ApiResponse(responseCode = "404", description = "Negocio no encontrado")
    })
    @GetMapping("/negocios/{id}/historial")
    public ResponseEntity<List<AnalisisPublicacionDTO>> historial(
            @Parameter(description = "Id del negocio") @PathVariable Long id,
            @RequestHeader(Sesion.USUARIO) Long usuarioId,
            @Parameter(description = "Desde (yyyy-MM-dd), opcional") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @Parameter(description = "Hasta (yyyy-MM-dd), opcional") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return ResponseEntity.ok(analisisService.historial(id, usuarioId, desde, hasta));
    }
}
