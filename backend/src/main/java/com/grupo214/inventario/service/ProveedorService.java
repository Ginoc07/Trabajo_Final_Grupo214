package com.grupo214.inventario.service;

import com.grupo214.inventario.dto.Dtos.ProveedorRequest;
import com.grupo214.inventario.exception.ApiException;
import com.grupo214.inventario.model.Proveedor;
import com.grupo214.inventario.repository.ProveedorRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class ProveedorService {

    private final ProveedorRepository proveedorRepository;

    public ProveedorService(ProveedorRepository proveedorRepository) {
        this.proveedorRepository = proveedorRepository;
    }

    public List<Proveedor> listar(boolean incluirInactivos) {
        return proveedorRepository.findAll(Sort.by("nombre")).stream()
                .filter(p -> incluirInactivos || p.activo)
                .collect(Collectors.toList());
    }

    public Proveedor obtener(String id) {
        return proveedorRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Proveedor no encontrado"));
    }

    public Proveedor crear(ProveedorRequest req) {
        Proveedor p = new Proveedor();
        aplicar(p, req);
        return proveedorRepository.save(p);
    }

    public Proveedor actualizar(String id, ProveedorRequest req) {
        Proveedor p = obtener(id);
        aplicar(p, req);
        return proveedorRepository.save(p);
    }

    /** Baja lógica: las órdenes de compra históricas siguen referenciando al proveedor. */
    public void desactivar(String id) {
        Proveedor p = obtener(id);
        p.activo = false;
        proveedorRepository.save(p);
    }

    private void aplicar(Proveedor p, ProveedorRequest req) {
        String cuit = req.cuit().trim();
        proveedorRepository.findByCuit(cuit).ifPresent(otro -> {
            if (!otro.id.equals(p.id)) {
                throw ApiException.conflict("Ya existe un proveedor con ese CUIT");
            }
        });
        p.nombre = req.nombre().trim();
        p.cuit = cuit;
        p.contacto = req.contacto();
        p.email = req.email();
        p.telefono = req.telefono();
        if (req.activo() != null) {
            p.activo = req.activo();
        }
    }
}
