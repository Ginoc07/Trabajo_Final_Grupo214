package com.grupo214.inventario.scheduler;

import com.grupo214.inventario.service.AlertaService;
import com.grupo214.inventario.service.NotificacionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TareasProgramadas {

    private static final Logger log = LoggerFactory.getLogger(TareasProgramadas.class);

    private final AlertaService alertaService;
    private final NotificacionService notificacionService;

    public TareasProgramadas(AlertaService alertaService, NotificacionService notificacionService) {
        this.alertaService = alertaService;
        this.notificacionService = notificacionService;
    }

    /** Todos los días a las 08:00 (hora de Argentina): alertas preventivas de vencimiento (regla 5). */
    @Scheduled(cron = "0 0 8 * * *", zone = "America/Argentina/Buenos_Aires")
    public void verificarVencimientos() {
        try {
            int creadas = alertaService.generarAlertasVencimiento();
            log.info("Verificación de vencimientos: {} alerta(s) nueva(s)", creadas);
        } catch (RuntimeException e) {
            log.error("Error en la verificación de vencimientos", e);
        }
    }

    /** Cada 10 minutos reintenta enviar los emails de alertas que no pudieron notificarse. */
    @Scheduled(fixedDelay = 600_000L, initialDelay = 120_000L)
    public void reintentarNotificaciones() {
        try {
            int enviadas = notificacionService.reintentarPendientes();
            if (enviadas > 0) {
                log.info("Reintento de notificaciones: {} email(s) enviado(s)", enviadas);
            }
        } catch (RuntimeException e) {
            log.error("Error reintentando notificaciones", e);
        }
    }
}
