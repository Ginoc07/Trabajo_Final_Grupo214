package com.grupo214.inventario.controller;

import com.grupo214.inventario.dto.Dtos.AnulacionRequest;
import com.grupo214.inventario.dto.Dtos.MovimientoRequest;
import com.grupo214.inventario.dto.Dtos.MovimientoResponse;
import com.grupo214.inventario.dto.Dtos.TransferenciaRequest;
import com.grupo214.inventario.model.Enums.TipoMovimiento;
import com.grupo214.inventario.security.AuthContext;
import com.grupo214.inventario.service.MovimientoService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/movimientos")
public class MovimientoController {

    private final MovimientoService movimientoService;

    public MovimientoController(MovimientoService movimientoService) {
        this.movimientoService = movimientoService;
    }

    @GetMapping
    public List<MovimientoResponse> listar(
            @RequestParam(required = false) String sucursalId,
            @RequestParam(required = false) String productoId,
            @RequestParam(required = false) TipoMovimiento tipo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "200") int limite) {
        return movimientoService.listar(AuthContext.actual(), sucursalId, productoId, tipo, desde, hasta, limite);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MovimientoResponse registrar(@Valid @RequestBody MovimientoRequest req) {
        return movimientoService.registrar(AuthContext.actual(), req);
    }

    @PostMapping("/transferencia")
    @ResponseStatus(HttpStatus.CREATED)
    public List<MovimientoResponse> transferir(@Valid @RequestBody TransferenciaRequest req) {
        return movimientoService.transferir(AuthContext.actual(), req);
    }

    @PostMapping("/{id}/anular")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public MovimientoResponse anular(@PathVariable String id, @RequestBody(required = false) AnulacionRequest req) {
        return movimientoService.anular(AuthContext.actual(), id, req == null ? null : req.motivo());
    }
}
