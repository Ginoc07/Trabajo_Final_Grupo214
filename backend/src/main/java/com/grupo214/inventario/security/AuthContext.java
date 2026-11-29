package com.grupo214.inventario.security;

import com.grupo214.inventario.exception.ApiException;
import com.grupo214.inventario.model.Enums.Rol;
import com.grupo214.inventario.model.Usuario;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Acceso al usuario autenticado y validación de la regla de negocio 7
 * (un encargado solo opera sobre su propia sucursal).
 */
public final class AuthContext {

    private AuthContext() {
    }

    public static Usuario actual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Usuario)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "No autenticado");
        }
        return (Usuario) auth.getPrincipal();
    }

    public static boolean esAdmin(Usuario usuario) {
        return usuario.rol == Rol.ADMIN_CENTRAL;
    }

    /** Lanza 403 si el usuario es encargado y la sucursal no es la suya. */
    public static void validarAccesoSucursal(Usuario usuario, String sucursalId) {
        if (esAdmin(usuario)) {
            return;
        }
        if (usuario.sucursalId == null || !usuario.sucursalId.equals(sucursalId)) {
            throw ApiException.forbidden("Solo podés operar sobre tu propia sucursal");
        }
    }
}
