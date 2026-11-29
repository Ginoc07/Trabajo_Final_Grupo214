package com.grupo214.inventario.service;

import com.grupo214.inventario.model.Alerta;
import com.grupo214.inventario.model.Enums.Rol;
import com.grupo214.inventario.model.Enums.TipoAlerta;
import com.grupo214.inventario.model.Usuario;
import com.grupo214.inventario.repository.AlertaRepository;
import com.grupo214.inventario.repository.UsuarioRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Envía por email (Brevo) las alertas generadas. El registro de la alerta es
 * independiente del resultado del envío: si falla, queda notificada=false y se reintenta.
 */
@Service
public class NotificacionService {

    private final AlertaRepository alertaRepository;
    private final UsuarioRepository usuarioRepository;
    private final BrevoClient brevoClient;

    public NotificacionService(AlertaRepository alertaRepository, UsuarioRepository usuarioRepository,
                               BrevoClient brevoClient) {
        this.alertaRepository = alertaRepository;
        this.usuarioRepository = usuarioRepository;
        this.brevoClient = brevoClient;
    }

    @Async
    public void enviarAlertaAsync(String alertaId) {
        alertaRepository.findById(alertaId).ifPresent(this::enviarAlerta);
    }

    /** Intenta enviar una alerta; marca notificada=true solo si Brevo aceptó el envío. */
    public boolean enviarAlerta(Alerta alerta) {
        if (alerta.notificada) {
            return true;
        }
        Set<String> destinatarios = destinatarios(alerta);
        String asunto = asunto(alerta.tipo);
        String html = "<h3>" + asunto + "</h3><p>" + escapar(alerta.mensaje) + "</p>"
                + "<p style=\"color:#666;font-size:12px\">Sistema de Gestión de Inventario - Grupo 214</p>";
        boolean ok = brevoClient.enviar(destinatarios, asunto, html);
        if (ok) {
            alerta.notificada = true;
            alerta.fechaNotificacion = Instant.now();
            alertaRepository.save(alerta);
        }
        return ok;
    }

    /** Reintenta las alertas pendientes (cola: notificada=false). */
    public int reintentarPendientes() {
        if (!brevoClient.habilitado()) {
            return 0;
        }
        int enviadas = 0;
        List<Alerta> pendientes = alertaRepository.findByNotificadaFalseAndResueltaFalseOrderByFechaGeneracionAsc();
        for (Alerta a : pendientes) {
            if (enviarAlerta(a)) {
                enviadas++;
            }
        }
        return enviadas;
    }

    private Set<String> destinatarios(Alerta alerta) {
        Set<String> emails = new LinkedHashSet<>();
        for (Usuario admin : usuarioRepository.findByRolAndActivoTrue(Rol.ADMIN_CENTRAL)) {
            emails.add(admin.email);
        }
        // Las alertas de aprobación de montos son solo para el administrador central
        if (alerta.tipo != TipoAlerta.APROBACION_MONTO && alerta.sucursalId != null) {
            for (Usuario u : usuarioRepository.findBySucursalIdAndActivoTrue(alerta.sucursalId)) {
                emails.add(u.email);
            }
        }
        return emails;
    }

    private static String asunto(TipoAlerta tipo) {
        switch (tipo) {
            case STOCK_MINIMO:
                return "Alerta: stock mínimo alcanzado";
            case VENCIMIENTO_PROXIMO:
                return "Alerta: producto próximo a vencer";
            default:
                return "Aprobación requerida: orden de compra";
        }
    }

    private static String escapar(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
