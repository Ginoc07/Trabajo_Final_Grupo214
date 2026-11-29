package com.grupo214.inventario.controller;

import com.grupo214.inventario.dto.Dtos.ProductoRequest;
import com.grupo214.inventario.dto.Dtos.ProductoResponse;
import com.grupo214.inventario.service.ProductoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/productos")
public class ProductoController {

    private final ProductoService productoService;

    public ProductoController(ProductoService productoService) {
        this.productoService = productoService;
    }

    @GetMapping
    public List<ProductoResponse> listar(@RequestParam(required = false) String q,
                                         @RequestParam(required = false) String categoriaId,
                                         @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        return productoService.listar(q, categoriaId, incluirInactivos);
    }

    @GetMapping("/{id}")
    public ProductoResponse obtener(@PathVariable String id) {
        return productoService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public ProductoResponse crear(@Valid @RequestBody ProductoRequest req) {
        return productoService.crear(req);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public ProductoResponse actualizar(@PathVariable String id, @Valid @RequestBody ProductoRequest req) {
        return productoService.actualizar(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public void desactivar(@PathVariable String id) {
        productoService.desactivar(id);
    }

    @PostMapping("/{id}/reactivar")
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public ProductoResponse reactivar(@PathVariable String id) {
        return productoService.reactivar(id);
    }
}
