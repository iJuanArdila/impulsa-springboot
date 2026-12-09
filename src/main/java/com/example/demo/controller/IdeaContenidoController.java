package com.example.demo.controller;

import com.example.demo.config.Sesion;
import com.example.demo.dto.IdeaContenidoDTO;
import com.example.demo.dto.ObjetivoMarketingDTO;
import com.example.demo.entity.ObjetivoMarketing;
import com.example.demo.service.IdeaContenidoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Ideas de contenido", description = "Sugerencias de publicaciones generadas con plantillas predefinidas")
public class IdeaContenidoController {

    private final IdeaContenidoService ideaContenidoService;

    @Operation(summary = "Listar objetivos de marketing",
            description = "Los cuatro objetivos disponibles, con el valor que espera la API y su descripción.")
    @ApiResponse(responseCode = "200", description = "Lista de objetivos")
    @GetMapping("/objetivos")
    public List<ObjetivoMarketingDTO> objetivos() {
        return Arrays.stream(ObjetivoMarketing.values())
                .map(o -> new ObjetivoMarketingDTO(o.name(), o.getDescripcion()))
                .toList();
    }

    @Operation(summary = "Generar ideas de contenido",
            description = "Devuelve tres ideas (formato, título, texto inicial y hashtags) según el negocio, "
                    + "el producto elegido y el objetivo de marketing. El producto es opcional.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Ideas generadas"),
            @ApiResponse(responseCode = "400", description = "Objetivo inválido o el producto no es del negocio"),
            @ApiResponse(responseCode = "404", description = "Negocio o producto no encontrado")
    })
    @GetMapping("/negocios/{id}/ideas")
    public ResponseEntity<List<IdeaContenidoDTO>> generarIdeas(
            @Parameter(description = "Id del negocio") @PathVariable Long id,
            @RequestHeader(Sesion.USUARIO) Long usuarioId,
            @Parameter(description = "Objetivo de marketing") @RequestParam ObjetivoMarketing objetivo,
            @Parameter(description = "Id del producto, opcional") @RequestParam(required = false) Long productoId) {
        return ResponseEntity.ok(ideaContenidoService.generarIdeas(id, usuarioId, productoId, objetivo));
    }
}
