package com.grupo214.inventario;

import com.grupo214.inventario.exception.ApiException;
import com.grupo214.inventario.model.Enums.Rol;
import com.grupo214.inventario.model.Usuario;
import com.grupo214.inventario.security.AuthContext;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Regla de negocio 7: un encargado solo puede operar sobre su propia sucursal. */
class ReglasNegocioTest {

    private Usuario encargado(String sucursalId) {
        Usuario u = new Usuario();
        u.id = "u1";
        u.rol = Rol.ENCARGADO_SUCURSAL;
        u.sucursalId = sucursalId;
        return u;
    }

    @Test
    void encargadoPuedeOperarSuSucursal() {
        assertDoesNotThrow(() -> AuthContext.validarAccesoSucursal(encargado("s1"), "s1"));
    }

    @Test
    void encargadoNoPuedeOperarOtraSucursal() {
        assertThrows(ApiException.class, () -> AuthContext.validarAccesoSucursal(encargado("s1"), "s2"));
    }

    @Test
    void administradorPuedeOperarCualquierSucursal() {
        Usuario admin = new Usuario();
        admin.id = "a1";
        admin.rol = Rol.ADMIN_CENTRAL;
        assertDoesNotThrow(() -> AuthContext.validarAccesoSucursal(admin, "cualquiera"));
    }
}
