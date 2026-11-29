package com.grupo214.inventario.controller;

import com.grupo214.inventario.dto.Dtos.SucursalRequest;
import com.grupo214.inventario.dto.Dtos.SucursalResponse;
import com.grupo214.inventario.security.AuthContext;
import com.grupo214.inventario.service.SucursalService;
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
@RequestMapping("/api/sucursales")
public class SucursalController {

    private final SucursalService sucursalService;

    public SucursalController(SucursalService sucursalService) {
        this.sucursalService = sucursalService;
    }

    @GetMapping
    public List<SucursalResponse> listar(@RequestParam(defaultValue = "false") boolean incluirInactivas) {
        return sucursalService.listar(AuthContext.actual(), incluirInactivas);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public SucursalResponse obtener(@PathVariable String id) {
        return sucursalService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public SucursalResponse crear(@Valid @RequestBody SucursalRequest req) {
        return sucursalService.crear(req);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public SucursalResponse actualizar(@PathVariable String id, @Valid @RequestBody SucursalRequest req) {
        return sucursalService.actualizar(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public void desactivar(@PathVariable String id) {
        sucursalService.desactivar(id);
    }

    @PostMapping("/{id}/reactivar")
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public SucursalResponse reactivar(@PathVariable String id) {
        return sucursalService.reactivar(id);
    }
}
