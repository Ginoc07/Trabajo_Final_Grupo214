package com.grupo214.inventario.service;

import com.grupo214.inventario.model.Categoria;
import com.grupo214.inventario.model.Producto;
import com.grupo214.inventario.model.Proveedor;
import com.grupo214.inventario.model.Sucursal;
import com.grupo214.inventario.model.Usuario;
import com.grupo214.inventario.repository.CategoriaRepository;
import com.grupo214.inventario.repository.ProductoRepository;
import com.grupo214.inventario.repository.ProveedorRepository;
import com.grupo214.inventario.repository.SucursalRepository;
import com.grupo214.inventario.repository.UsuarioRepository;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Resuelve nombres a partir de ids (el modelo documental no tiene JOIN: las
 * referencias se resuelven en la capa de servicio).
 */
@Component
public class Lookup {

    /** Zona horaria usada para interpretar fechas sin hora (reportes, vencimientos). */
    public static final ZoneId ZONA = ZoneId.of("America/Argentina/Buenos_Aires");

    private final ProductoRepository productoRepository;
    private final SucursalRepository sucursalRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProveedorRepository proveedorRepository;
    private final CategoriaRepository categoriaRepository;

    public Lookup(ProductoRepository productoRepository, SucursalRepository sucursalRepository,
                  UsuarioRepository usuarioRepository, ProveedorRepository proveedorRepository,
                  CategoriaRepository categoriaRepository) {
        this.productoRepository = productoRepository;
        this.sucursalRepository = sucursalRepository;
        this.usuarioRepository = usuarioRepository;
        this.proveedorRepository = proveedorRepository;
        this.categoriaRepository = categoriaRepository;
    }

    public Map<String, Producto> productos(Collection<String> ids) {
        Map<String, Producto> mapa = new HashMap<>();
        productoRepository.findAllById(limpiar(ids)).forEach(p -> mapa.put(p.id, p));
        return mapa;
    }

    public Map<String, Sucursal> sucursales(Collection<String> ids) {
        Map<String, Sucursal> mapa = new HashMap<>();
        sucursalRepository.findAllById(limpiar(ids)).forEach(s -> mapa.put(s.id, s));
        return mapa;
    }

    public Map<String, Usuario> usuarios(Collection<String> ids) {
        Map<String, Usuario> mapa = new HashMap<>();
        usuarioRepository.findAllById(limpiar(ids)).forEach(u -> mapa.put(u.id, u));
        return mapa;
    }

    public Map<String, Proveedor> proveedores(Collection<String> ids) {
        Map<String, Proveedor> mapa = new HashMap<>();
        proveedorRepository.findAllById(limpiar(ids)).forEach(p -> mapa.put(p.id, p));
        return mapa;
    }

    public Map<String, Categoria> categorias(Collection<String> ids) {
        Map<String, Categoria> mapa = new HashMap<>();
        categoriaRepository.findAllById(limpiar(ids)).forEach(c -> mapa.put(c.id, c));
        return mapa;
    }

    public static String nombre(Producto p) {
        return p == null ? null : p.nombre;
    }

    public static String nombre(Sucursal s) {
        return s == null ? null : s.nombre;
    }

    public static String nombre(Usuario u) {
        return u == null ? null : u.nombre;
    }

    private static Set<String> limpiar(Collection<String> ids) {
        Set<String> set = new HashSet<>();
        for (String id : ids) {
            if (id != null) {
                set.add(id);
            }
        }
        return set;
    }
}
