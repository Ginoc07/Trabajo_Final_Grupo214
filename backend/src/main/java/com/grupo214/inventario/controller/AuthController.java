package com.grupo214.inventario.controller;

import com.grupo214.inventario.dto.Dtos.LoginRequest;
import com.grupo214.inventario.dto.Dtos.LoginResponse;
import com.grupo214.inventario.dto.Dtos.UsuarioResponse;
import com.grupo214.inventario.security.AuthContext;
import com.grupo214.inventario.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final UsuarioService usuarioService;

    public AuthController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return usuarioService.login(req.email(), req.password());
    }

    @GetMapping("/auth/me")
    public UsuarioResponse me() {
        return usuarioService.perfil(AuthContext.actual());
    }

    /** Endpoint público para el health check del hosting. */
    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
