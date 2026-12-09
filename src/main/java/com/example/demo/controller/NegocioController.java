package com.example.demo.controller;

import com.example.demo.config.Sesion;
import com.example.demo.dto.NegocioRequestDTO;
import com.example.demo.dto.NegocioResponseDTO;
import com.example.demo.service.NegocioService;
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
@RequestMapping("/api/v1/negocios")
@RequiredArgsConstructor
@Tag(name = "Negocios", description = "CRUD de los negocios (emprendimientos) registrados")
public class NegocioController {

    private final NegocioService negocioService;

    @Operation(summary = "Listar negocios", description = "Devuelve todos los negocios registrados.")
    @ApiResponse(responseCode = "200", description = "Lista de negocios")
    @GetMapping
    public ResponseEntity<List<NegocioResponseDTO>> listar(@RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return ResponseEntity.ok(negocioService.listar(usuarioId));
    }

    @Operation(summary = "Obtener un negocio por id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Negocio encontrado"),
            @ApiResponse(responseCode = "404", description = "Negocio no encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<NegocioResponseDTO> obtener(@Parameter(description = "Id del negocio") @PathVariable Long id,
                                  @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return negocioService.buscarPorId(id, usuarioId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Crear un negocio")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Negocio creado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos")
    })
    @PostMapping
    public ResponseEntity<NegocioResponseDTO> crear(@Valid @RequestBody NegocioRequestDTO dto,
                                  @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(negocioService.crear(dto, usuarioId));
    }

    @Operation(summary = "Actualizar el negocio", description = "Reemplaza todos los datos del negocio indicado.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Negocio actualizado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "404", description = "Negocio no encontrado")
    })
    @PutMapping("/{id}")
    public ResponseEntity<NegocioResponseDTO> actualizar(@Parameter(description = "Id del negocio") @PathVariable Long id,
                                                         @Valid @RequestBody NegocioRequestDTO dto,
                                  @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return negocioService.actualizar(id, dto, usuarioId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Eliminar el negocio")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Negocio eliminado"),
            @ApiResponse(responseCode = "404", description = "Negocio no encontrado"),
            @ApiResponse(responseCode = "409", description = "Tiene registros dependientes y no se puede eliminar")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@Parameter(description = "Id del negocio") @PathVariable Long id,
                                  @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return negocioService.eliminar(id, usuarioId)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}
