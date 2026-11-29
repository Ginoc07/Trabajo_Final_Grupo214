package com.grupo214.inventario.controller;

import com.grupo214.inventario.dto.Dtos.ProveedorRequest;
import com.grupo214.inventario.model.Proveedor;
import com.grupo214.inventario.service.ProveedorService;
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
@RequestMapping("/api/proveedores")
@PreAuthorize("hasRole('ADMIN_CENTRAL')")
public class ProveedorController {

    private final ProveedorService proveedorService;

    public ProveedorController(ProveedorService proveedorService) {
        this.proveedorService = proveedorService;
    }

    @GetMapping
    public List<Proveedor> listar(@RequestParam(defaultValue = "false") boolean incluirInactivos) {
        return proveedorService.listar(incluirInactivos);
    }

    @GetMapping("/{id}")
    public Proveedor obtener(@PathVariable String id) {
        return proveedorService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Proveedor crear(@Valid @RequestBody ProveedorRequest req) {
        return proveedorService.crear(req);
    }

    @PutMapping("/{id}")
    public Proveedor actualizar(@PathVariable String id, @Valid @RequestBody ProveedorRequest req) {
        return proveedorService.actualizar(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desactivar(@PathVariable String id) {
        proveedorService.desactivar(id);
    }
}
