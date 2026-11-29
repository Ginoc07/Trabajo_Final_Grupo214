package com.grupo214.inventario.controller;

import com.grupo214.inventario.dto.Dtos.OrdenCompraRequest;
import com.grupo214.inventario.dto.Dtos.OrdenCompraResponse;
import com.grupo214.inventario.dto.Dtos.RecepcionRequest;
import com.grupo214.inventario.model.Enums.EstadoOrden;
import com.grupo214.inventario.security.AuthContext;
import com.grupo214.inventario.service.OrdenCompraService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ordenes-compra")
public class OrdenCompraController {

    private final OrdenCompraService ordenService;

    public OrdenCompraController(OrdenCompraService ordenService) {
        this.ordenService = ordenService;
    }

    @GetMapping
    public List<OrdenCompraResponse> listar(@RequestParam(required = false) EstadoOrden estado) {
        return ordenService.listar(AuthContext.actual(), estado);
    }

    /** Umbral configurado a partir del cual una orden requiere aprobación. */
    @GetMapping("/configuracion")
    public Map<String, BigDecimal> configuracion() {
        return Map.of("umbralAprobacion", ordenService.getUmbral());
    }

    @GetMapping("/{id}")
    public OrdenCompraResponse obtener(@PathVariable String id) {
        return ordenService.obtener(AuthContext.actual(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public OrdenCompraResponse crear(@Valid @RequestBody OrdenCompraRequest req) {
        return ordenService.crear(AuthContext.actual(), req);
    }

    @PostMapping("/{id}/aprobar")
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public OrdenCompraResponse aprobar(@PathVariable String id) {
        return ordenService.aprobar(AuthContext.actual(), id);
    }

    @PostMapping("/{id}/rechazar")
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public OrdenCompraResponse rechazar(@PathVariable String id) {
        return ordenService.rechazar(AuthContext.actual(), id);
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public OrdenCompraResponse cancelar(@PathVariable String id) {
        return ordenService.cancelar(id);
    }

    @PostMapping("/{id}/recibir")
    public OrdenCompraResponse recibir(@PathVariable String id, @RequestBody(required = false) RecepcionRequest req) {
        return ordenService.recibir(AuthContext.actual(), id, req);
    }
}
