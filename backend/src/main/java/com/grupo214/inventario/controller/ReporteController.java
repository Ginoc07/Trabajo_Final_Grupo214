package com.grupo214.inventario.controller;

import com.grupo214.inventario.dto.Dtos.ConsolidadoItem;
import com.grupo214.inventario.dto.Dtos.DashboardResponse;
import com.grupo214.inventario.dto.Dtos.ResumenMovimientos;
import com.grupo214.inventario.dto.Dtos.VencimientoItem;
import com.grupo214.inventario.security.AuthContext;
import com.grupo214.inventario.service.ReporteService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class ReporteController {

    private final ReporteService reporteService;

    public ReporteController(ReporteService reporteService) {
        this.reporteService = reporteService;
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard() {
        return reporteService.dashboard(AuthContext.actual());
    }

    @GetMapping("/reportes/stock-consolidado")
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public List<ConsolidadoItem> stockConsolidado() {
        return reporteService.stockConsolidado();
    }

    @GetMapping("/reportes/movimientos")
    public ResumenMovimientos movimientos(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String sucursalId) {
        return reporteService.resumenMovimientos(AuthContext.actual(), desde, hasta, sucursalId);
    }

    @GetMapping("/reportes/vencimientos")
    public List<VencimientoItem> vencimientos(@RequestParam(required = false) Integer dias) {
        return reporteService.vencimientos(AuthContext.actual(), dias);
    }
}
