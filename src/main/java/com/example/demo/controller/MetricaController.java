package com.example.demo.controller;

import com.example.demo.config.Sesion;
import com.example.demo.dto.MetricaRequestDTO;
import com.example.demo.dto.MetricaResponseDTO;
import com.example.demo.service.MetricaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/metricas")
@RequiredArgsConstructor
@Tag(name = "Métricas", description = "CRUD de las métricas de rendimiento de cada publicación")
public class MetricaController {

    private final MetricaService metricaService;

    @Operation(summary = "Listar métricas", description = "Devuelve todas las métricas registradas.")
    @ApiResponse(responseCode = "200", description = "Lista de métricas")
    @GetMapping
    public ResponseEntity<List<MetricaResponseDTO>> listar(@RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return ResponseEntity.ok(metricaService.listar(usuarioId));
    }

    @Operation(summary = "Obtener una métrica por id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Métrica encontrada"),
            @ApiResponse(responseCode = "404", description = "Métrica no encontrada")
    })
    @GetMapping("/{id}")
    public ResponseEntity<MetricaResponseDTO> obtener(@Parameter(description = "Id de la métrica") @PathVariable Long id,
                                  @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return metricaService.buscarPorId(id, usuarioId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Crear una métrica")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Métrica creada"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "404", description = "No existe la publicación indicadoa")
    })
    @PostMapping
    public ResponseEntity<MetricaResponseDTO> crear(@Valid @RequestBody MetricaRequestDTO dto,
                                  @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(metricaService.crear(dto, usuarioId));
    }

    @Operation(summary = "Actualizar la métrica", description = "Reemplaza todos los datos de la métrica indicada.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Métrica actualizada"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "404", description = "No existe la métrica o la publicación indicadoa")
    })
    @PutMapping("/{id}")
    public ResponseEntity<MetricaResponseDTO> actualizar(@Parameter(description = "Id de la métrica") @PathVariable Long id,
                                                         @Valid @RequestBody MetricaRequestDTO dto,
                                  @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return metricaService.actualizar(id, dto, usuarioId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Eliminar la métrica")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Métrica eliminada"),
            @ApiResponse(responseCode = "404", description = "Métrica no encontrada")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@Parameter(description = "Id de la métrica") @PathVariable Long id,
                                  @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return metricaService.eliminar(id, usuarioId)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}
