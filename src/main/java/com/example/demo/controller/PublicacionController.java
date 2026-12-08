package com.example.demo.controller;

import com.example.demo.dto.PublicacionRequestDTO;
import com.example.demo.dto.PublicacionResponseDTO;
import com.example.demo.service.PublicacionService;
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
@RequestMapping("/api/v1/publicaciones")
@RequiredArgsConstructor
@Tag(name = "Publicaciones", description = "CRUD de las publicaciones planeadas para redes sociales")
public class PublicacionController {

    private final PublicacionService publicacionService;

    @Operation(summary = "Listar publicaciones", description = "Devuelve todas las publicaciones registradas.")
    @ApiResponse(responseCode = "200", description = "Lista de publicaciones")
    @GetMapping
    public ResponseEntity<List<PublicacionResponseDTO>> listar() {
        return ResponseEntity.ok(publicacionService.listar());
    }

    @Operation(summary = "Obtener una publicación por id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Publicación encontrada"),
            @ApiResponse(responseCode = "404", description = "Publicación no encontrada")
    })
    @GetMapping("/{id}")
    public ResponseEntity<PublicacionResponseDTO> obtener(@Parameter(description = "Id de la publicación") @PathVariable Long id) {
        return publicacionService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Crear una publicación")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Publicación creada"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "404", description = "No existe el negocio indicado")
    })
    @PostMapping
    public ResponseEntity<PublicacionResponseDTO> crear(@Valid @RequestBody PublicacionRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(publicacionService.crear(dto));
    }

    @Operation(summary = "Actualizar la publicación", description = "Reemplaza todos los datos de la publicación indicada.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Publicación actualizada"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "404", description = "No existe la publicación o el negocio indicado")
    })
    @PutMapping("/{id}")
    public ResponseEntity<PublicacionResponseDTO> actualizar(@Parameter(description = "Id de la publicación") @PathVariable Long id,
                                                         @Valid @RequestBody PublicacionRequestDTO dto) {
        return publicacionService.actualizar(id, dto)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Eliminar la publicación")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Publicación eliminada"),
            @ApiResponse(responseCode = "404", description = "Publicación no encontrada"),
            @ApiResponse(responseCode = "409", description = "Tiene registros dependientes y no se puede eliminar")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@Parameter(description = "Id de la publicación") @PathVariable Long id) {
        return publicacionService.eliminar(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}
