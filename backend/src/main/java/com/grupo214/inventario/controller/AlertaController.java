package com.grupo214.inventario.controller;

import com.grupo214.inventario.dto.Dtos.AlertaResponse;
import com.grupo214.inventario.model.Enums.TipoAlerta;
import com.grupo214.inventario.security.AuthContext;
import com.grupo214.inventario.service.AlertaService;
import com.grupo214.inventario.service.NotificacionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/alertas")
public class AlertaController {

    private final AlertaService alertaService;
    private final NotificacionService notificacionService;

    public AlertaController(AlertaService alertaService, NotificacionService notificacionService) {
        this.alertaService = alertaService;
        this.notificacionService = notificacionService;
    }

    @GetMapping
    public List<AlertaResponse> listar(@RequestParam(required = false) Boolean resuelta,
                                       @RequestParam(required = false) String sucursalId,
                                       @RequestParam(required = false) TipoAlerta tipo) {
        return alertaService.listar(AuthContext.actual(), resuelta, sucursalId, tipo);
    }

    @PatchMapping("/{id}/resolver")
    public AlertaResponse resolver(@PathVariable String id) {
        return alertaService.resolver(AuthContext.actual(), id);
    }

    /**
     * Ejecuta manualmente la verificación de vencimientos y el reintento de emails pendientes
     * (útil en hostings gratuitos donde el servidor puede estar dormido a la hora del proceso diario).
     */
    @PostMapping("/verificar")
    @PreAuthorize("hasRole('ADMIN_CENTRAL')")
    public Map<String, Object> verificar() {
        int nuevas = alertaService.generarAlertasVencimiento();
        int enviadas = notificacionService.reintentarPendientes();
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("alertasVencimientoGeneradas", nuevas);
        resp.put("emailsEnviados", enviadas);
        return resp;
    }
}
