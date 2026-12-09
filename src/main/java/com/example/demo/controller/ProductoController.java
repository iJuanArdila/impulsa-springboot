package com.example.demo.controller;

import com.example.demo.config.Sesion;
import com.example.demo.dto.ProductoRequestDTO;
import com.example.demo.dto.ProductoResponseDTO;
import com.example.demo.service.ProductoService;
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
@RequestMapping("/api/v1/productos")
@RequiredArgsConstructor
@Tag(name = "Productos", description = "CRUD de los productos de cada negocio")
public class ProductoController {

    private final ProductoService productoService;

    @Operation(summary = "Listar productos", description = "Devuelve todos los productos registrados.")
    @ApiResponse(responseCode = "200", description = "Lista de productos")
    @GetMapping
    public ResponseEntity<List<ProductoResponseDTO>> listar(@RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return ResponseEntity.ok(productoService.listar(usuarioId));
    }

    @Operation(summary = "Obtener un producto por id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Producto encontrado"),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<ProductoResponseDTO> obtener(@Parameter(description = "Id del producto") @PathVariable Long id,
                                  @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return productoService.buscarPorId(id, usuarioId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Crear un producto")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Producto creado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "404", description = "No existe el negocio indicado")
    })
    @PostMapping
    public ResponseEntity<ProductoResponseDTO> crear(@Valid @RequestBody ProductoRequestDTO dto,
                                  @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productoService.crear(dto, usuarioId));
    }

    @Operation(summary = "Actualizar el producto", description = "Reemplaza todos los datos del producto indicado.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Producto actualizado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "404", description = "No existe el producto o el negocio indicado")
    })
    @PutMapping("/{id}")
    public ResponseEntity<ProductoResponseDTO> actualizar(@Parameter(description = "Id del producto") @PathVariable Long id,
                                                         @Valid @RequestBody ProductoRequestDTO dto,
                                  @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return productoService.actualizar(id, dto, usuarioId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Eliminar el producto")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Producto eliminado"),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@Parameter(description = "Id del producto") @PathVariable Long id,
                                  @RequestHeader(Sesion.USUARIO) Long usuarioId) {
        return productoService.eliminar(id, usuarioId)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}
