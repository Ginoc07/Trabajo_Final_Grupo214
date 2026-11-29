package com.grupo214.inventario.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cliente de la API REST de Brevo (email transaccional).
 * Si no hay API key configurada, el envío se omite y se deja registro en el log;
 * las alertas igualmente se guardan en la colección "alerta" (ver riesgos del README).
 */
@Component
public class BrevoClient {

    private static final Logger log = LoggerFactory.getLogger(BrevoClient.class);

    private final String apiKey;
    private final String senderEmail;
    private final String senderName;
    private final RestClient rest;

    public BrevoClient(@Value("${app.brevo.api-key:}") String apiKey,
                       @Value("${app.brevo.sender-email:}") String senderEmail,
                       @Value("${app.brevo.sender-name:Inventario}") String senderName) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.senderEmail = senderEmail == null ? "" : senderEmail.trim();
        this.senderName = senderName;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.rest = RestClient.builder()
                .baseUrl("https://api.brevo.com/v3")
                .requestFactory(factory)
                .build();
    }

    public boolean habilitado() {
        return !apiKey.isEmpty() && !senderEmail.isEmpty();
    }

    /** @return true si Brevo aceptó el envío. */
    public boolean enviar(Collection<String> destinatarios, String asunto, String html) {
        if (destinatarios == null || destinatarios.isEmpty()) {
            return false;
        }
        if (!habilitado()) {
            log.info("Brevo no configurado: se omite el email \"{}\" para {}", asunto, destinatarios);
            return false;
        }
        List<Map<String, String>> to = new ArrayList<>();
        for (String email : destinatarios) {
            Map<String, String> d = new LinkedHashMap<>();
            d.put("email", email);
            to.add(d);
        }
        Map<String, Object> sender = new LinkedHashMap<>();
        sender.put("name", senderName);
        sender.put("email", senderEmail);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sender", sender);
        body.put("to", to);
        body.put("subject", asunto);
        body.put("htmlContent", html);
        try {
            rest.post()
                    .uri("/smtp/email")
                    .header("api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception e) {
            log.warn("No se pudo enviar el email por Brevo: {}", e.getMessage());
            return false;
        }
    }
}
