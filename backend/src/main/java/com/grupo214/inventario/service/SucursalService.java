package com.grupo214.inventario.service;

import com.grupo214.inventario.dto.Dtos.SucursalRequest;
import com.grupo214.inventario.dto.Dtos.SucursalResponse;
import com.grupo214.inventario.exception.ApiException;
import com.grupo214.inventario.model.Sucursal;
import com.grupo214.inventario.model.Usuario;
import com.grupo214.inventario.repository.StockSucursalRepository;
import com.grupo214.inventario.repository.SucursalRepository;
import com.grupo214.inventario.repository.UsuarioRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SucursalService {

    private final SucursalRepository sucursalRepository;
    private final UsuarioRepository usuarioRepository;
    private final StockSucursalRepository stockRepository;
    private final Lookup lookup;

    public SucursalService(SucursalRepository sucursalRepository, UsuarioRepository usuarioRepository,
                           StockSucursalRepository stockRepository, Lookup lookup) {
        this.sucursalRepository = sucursalRepository;
        this.usuarioRepository = usuarioRepository;
        this.stockRepository = stockRepository;
        this.lookup = lookup;
    }

    /**
     * Todos los usuarios autenticados pueden listar las sucursales (los encargados lo necesitan para
     * elegir el destino de una transferencia); las inactivas solo las ve el administrador central.
     * El acceso al STOCK sí queda restringido por sucursal (regla 7).
     */
    public List<SucursalResponse> listar(Usuario actor, boolean incluirInactivas) {
        boolean puedeVerInactivas = incluirInactivas && actor.rol == com.grupo214.inventario.model.Enums.Rol.ADMIN_CENTRAL;
        List<Sucursal> sucursales = sucursalRepository.findAll(Sort.by("nombre")).stream()
                .filter(s -> puedeVerInactivas || s.activa)
                .collect(Collectors.toList());
        Map<String, Usuario> responsables = lookup.usuarios(
                sucursales.stream().map(s -> s.responsableId).collect(Collectors.toList()));
        List<SucursalResponse> resp = new ArrayList<>();
        for (Sucursal s : sucursales) {
            resp.add(toResponse(s, responsables.get(s.responsableId)));
        }
        return resp;
    }

    public SucursalResponse obtener(String id) {
        Sucursal s = buscar(id);
        return toResponse(s, s.responsableId == null ? null : usuarioRepository.findById(s.responsableId).orElse(null));
    }

    public SucursalResponse crear(SucursalRequest req) {
        Sucursal s = new Sucursal();
        s.fechaCreacion = Instant.now();
        aplicar(s, req);
        return obtenerTrasGuardar(sucursalRepository.save(s));
    }

    public SucursalResponse actualizar(String id, SucursalRequest req) {
        Sucursal s = buscar(id);
        aplicar(s, req);
        return obtenerTrasGuardar(sucursalRepository.save(s));
    }

    /** Baja lógica. No se permite si todavía hay mercadería en la sucursal. */
    public void desactivar(String id) {
        Sucursal s = buscar(id);
        boolean conStock = stockRepository.findBySucursalId(s.id).stream().anyMatch(x -> x.cantidadActual > 0);
        if (conStock) {
            throw ApiException.conflict("No se puede dar de baja: la sucursal todavía tiene stock");
        }
        s.activa = false;
        sucursalRepository.save(s);
    }

    public SucursalResponse reactivar(String id) {
        Sucursal s = buscar(id);
        s.activa = true;
        return obtenerTrasGuardar(sucursalRepository.save(s));
    }

    private void aplicar(Sucursal s, SucursalRequest req) {
        String nombre = req.nombre().trim();
        sucursalRepository.findByNombreIgnoreCase(nombre).ifPresent(otra -> {
            if (!otra.id.equals(s.id)) {
                throw ApiException.conflict("Ya existe una sucursal con ese nombre");
            }
        });
        s.nombre = nombre;
        s.direccion = req.direccion().trim();
        if (req.responsableId() == null || req.responsableId().isBlank()) {
            s.responsableId = null;
        } else {
            if (!usuarioRepository.existsById(req.responsableId())) {
                throw ApiException.badRequest("El responsable indicado no existe");
            }
            s.responsableId = req.responsableId();
        }
    }

    private Sucursal buscar(String id) {
        return sucursalRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Sucursal no encontrada"));
    }

    private SucursalResponse obtenerTrasGuardar(Sucursal s) {
        return toResponse(s, s.responsableId == null ? null : usuarioRepository.findById(s.responsableId).orElse(null));
    }

    private SucursalResponse toResponse(Sucursal s, Usuario responsable) {
        return new SucursalResponse(s.id, s.nombre, s.direccion, s.responsableId,
                responsable == null ? null : responsable.nombre, s.activa, s.fechaCreacion);
    }
}
