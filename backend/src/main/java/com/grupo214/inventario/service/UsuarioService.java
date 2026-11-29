package com.grupo214.inventario.service;

import com.grupo214.inventario.dto.Dtos.LoginResponse;
import com.grupo214.inventario.dto.Dtos.UsuarioRequest;
import com.grupo214.inventario.dto.Dtos.UsuarioResponse;
import com.grupo214.inventario.exception.ApiException;
import com.grupo214.inventario.model.Enums.Rol;
import com.grupo214.inventario.model.Sucursal;
import com.grupo214.inventario.model.Usuario;
import com.grupo214.inventario.repository.SucursalRepository;
import com.grupo214.inventario.repository.UsuarioRepository;
import com.grupo214.inventario.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final SucursalRepository sucursalRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Lookup lookup;

    public UsuarioService(UsuarioRepository usuarioRepository, SucursalRepository sucursalRepository,
                          PasswordEncoder passwordEncoder, JwtService jwtService, Lookup lookup) {
        this.usuarioRepository = usuarioRepository;
        this.sucursalRepository = sucursalRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.lookup = lookup;
    }

    // ---------- Autenticación (RF-14) ----------

    public LoginResponse login(String email, String password) {
        Usuario usuario = usuarioRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas"));
        if (!usuario.activo || !passwordEncoder.matches(password, usuario.passwordHash)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas");
        }
        usuario.ultimoAcceso = Instant.now();
        usuarioRepository.save(usuario);
        return new LoginResponse(jwtService.generarToken(usuario), toResponse(usuario, null));
    }

    public UsuarioResponse perfil(Usuario actor) {
        return toResponse(actor, null);
    }

    // ---------- ABM de usuarios ----------

    public List<UsuarioResponse> listar() {
        List<Usuario> usuarios = usuarioRepository.findAll();
        Map<String, Sucursal> sucursales = lookup.sucursales(
                usuarios.stream().map(u -> u.sucursalId).collect(Collectors.toList()));
        List<UsuarioResponse> resp = new ArrayList<>();
        for (Usuario u : usuarios) {
            resp.add(toResponse(u, sucursales.get(u.sucursalId)));
        }
        return resp;
    }

    public UsuarioResponse obtener(String id) {
        return toResponse(buscar(id), null);
    }

    public UsuarioResponse crear(UsuarioRequest req) {
        String email = req.email().trim().toLowerCase();
        if (usuarioRepository.existsByEmail(email)) {
            throw ApiException.conflict("Ya existe un usuario con ese email");
        }
        if (req.password() == null || req.password().length() < 8) {
            throw ApiException.badRequest("La contraseña debe tener al menos 8 caracteres");
        }
        Usuario u = new Usuario();
        u.email = email;
        u.passwordHash = passwordEncoder.encode(req.password());
        u.fechaCreacion = Instant.now();
        aplicar(u, req);
        return toResponse(usuarioRepository.save(u), null);
    }

    public UsuarioResponse actualizar(Usuario actor, String id, UsuarioRequest req) {
        Usuario u = buscar(id);
        String email = req.email().trim().toLowerCase();
        if (!email.equals(u.email) && usuarioRepository.existsByEmail(email)) {
            throw ApiException.conflict("Ya existe un usuario con ese email");
        }
        if (u.id.equals(actor.id) && (Boolean.FALSE.equals(req.activo()) || req.rol() != u.rol)) {
            throw ApiException.badRequest("No podés desactivarte ni cambiarte el rol a vos mismo");
        }
        u.email = email;
        if (req.password() != null && !req.password().isBlank()) {
            if (req.password().length() < 8) {
                throw ApiException.badRequest("La contraseña debe tener al menos 8 caracteres");
            }
            u.passwordHash = passwordEncoder.encode(req.password());
        }
        aplicar(u, req);
        return toResponse(usuarioRepository.save(u), null);
    }

    /** Baja lógica. */
    public void desactivar(Usuario actor, String id) {
        Usuario u = buscar(id);
        if (u.id.equals(actor.id)) {
            throw ApiException.badRequest("No podés darte de baja a vos mismo");
        }
        u.activo = false;
        usuarioRepository.save(u);
    }

    private void aplicar(Usuario u, UsuarioRequest req) {
        u.nombre = req.nombre().trim();
        u.rol = req.rol();
        if (req.rol() == Rol.ENCARGADO_SUCURSAL) {
            if (req.sucursalId() == null || req.sucursalId().isBlank()) {
                throw ApiException.badRequest("Un encargado debe tener una sucursal asignada");
            }
            if (!sucursalRepository.existsById(req.sucursalId())) {
                throw ApiException.badRequest("La sucursal indicada no existe");
            }
            u.sucursalId = req.sucursalId();
        } else {
            u.sucursalId = null; // el administrador central no pertenece a una sucursal
        }
        if (req.activo() != null) {
            u.activo = req.activo();
        }
    }

    private Usuario buscar(String id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Usuario no encontrado"));
    }

    private UsuarioResponse toResponse(Usuario u, Sucursal sucursal) {
        Sucursal s = sucursal;
        if (s == null && u.sucursalId != null) {
            s = sucursalRepository.findById(u.sucursalId).orElse(null);
        }
        return new UsuarioResponse(u.id, u.nombre, u.email, u.rol, u.sucursalId,
                s == null ? null : s.nombre, u.activo, u.fechaCreacion, u.ultimoAcceso);
    }
}
