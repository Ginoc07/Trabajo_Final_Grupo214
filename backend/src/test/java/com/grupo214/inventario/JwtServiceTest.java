package com.grupo214.inventario;

import com.grupo214.inventario.model.Enums.Rol;
import com.grupo214.inventario.model.Usuario;
import com.grupo214.inventario.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private JwtService crearServicio() throws Exception {
        JwtService service = new JwtService();
        ReflectionTestUtils.setField(service, "secret", "un-secreto-de-prueba-con-mas-de-32-caracteres");
        ReflectionTestUtils.setField(service, "expirationMinutes", 5L);
        Method init = JwtService.class.getDeclaredMethod("init");
        init.setAccessible(true);
        init.invoke(service);
        return service;
    }

    @Test
    void generaYValidaToken() throws Exception {
        JwtService service = crearServicio();
        Usuario u = new Usuario();
        u.id = "abc123";
        u.rol = Rol.ADMIN_CENTRAL;

        String token = service.generarToken(u);

        assertEquals("abc123", service.obtenerUsuarioId(token).orElse(null));
    }

    @Test
    void rechazaTokenAlterado() throws Exception {
        JwtService service = crearServicio();
        Usuario u = new Usuario();
        u.id = "abc123";
        u.rol = Rol.ENCARGADO_SUCURSAL;

        String token = service.generarToken(u);

        assertTrue(service.obtenerUsuarioId(token + "x").isEmpty());
        assertTrue(service.obtenerUsuarioId("no-es-un-token").isEmpty());
    }
}
