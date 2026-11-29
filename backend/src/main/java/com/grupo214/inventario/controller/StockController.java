package com.grupo214.inventario.controller;

import com.grupo214.inventario.dto.Dtos.StockMinimoRequest;
import com.grupo214.inventario.dto.Dtos.StockResponse;
import com.grupo214.inventario.security.AuthContext;
import com.grupo214.inventario.service.StockService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/stock")
public class StockController {

    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @GetMapping
    public List<StockResponse> listar(@RequestParam(required = false) String sucursalId,
                                      @RequestParam(required = false) String productoId,
                                      @RequestParam(defaultValue = "false") boolean soloBajoMinimo,
                                      @RequestParam(required = false) String q) {
        return stockService.listar(AuthContext.actual(), sucursalId, productoId, soloBajoMinimo, q);
    }

    @PutMapping("/minimo")
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public StockResponse configurarMinimo(@Valid @RequestBody StockMinimoRequest req) {
        return stockService.configurarMinimo(req);
    }
}
