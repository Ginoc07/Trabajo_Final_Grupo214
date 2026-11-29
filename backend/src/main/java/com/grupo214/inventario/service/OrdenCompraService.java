package com.grupo214.inventario.service;

import com.grupo214.inventario.dto.Dtos.ItemOrdenRequest;
import com.grupo214.inventario.dto.Dtos.ItemOrdenResponse;
import com.grupo214.inventario.dto.Dtos.OrdenCompraRequest;
import com.grupo214.inventario.dto.Dtos.OrdenCompraResponse;
import com.grupo214.inventario.dto.Dtos.RecepcionRequest;
import com.grupo214.inventario.exception.ApiException;
import com.grupo214.inventario.model.Enums.EstadoOrden;
import com.grupo214.inventario.model.Enums.SubtipoMovimiento;
import com.grupo214.inventario.model.Enums.TipoMovimiento;
import com.grupo214.inventario.model.ItemOrdenCompra;
import com.grupo214.inventario.model.OrdenCompra;
import com.grupo214.inventario.model.Producto;
import com.grupo214.inventario.model.Proveedor;
import com.grupo214.inventario.model.Sucursal;
import com.grupo214.inventario.model.Usuario;
import com.grupo214.inventario.repository.ItemOrdenCompraRepository;
import com.grupo214.inventario.repository.OrdenCompraRepository;
import com.grupo214.inventario.repository.ProductoRepository;
import com.grupo214.inventario.repository.ProveedorRepository;
import com.grupo214.inventario.repository.SucursalRepository;
import com.grupo214.inventario.security.AuthContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Órdenes de compra a proveedores (RF-12) con circuito de aprobación de montos (regla 8).
 *
 * Estados: PENDIENTE (requiere aprobación) -> APROBADA -> RECIBIDA; también RECHAZADA y CANCELADA.
 * Las órdenes que no superan el umbral nacen APROBADAS. Al recibirse, la mercadería ingresa a la
 * sucursal destino como movimientos ENTRADA/COMPRA (regla 9).
 */
@Service
public class OrdenCompraService {

    private final OrdenCompraRepository ordenRepository;
    private final ItemOrdenCompraRepository itemRepository;
    private final ProveedorRepository proveedorRepository;
    private final ProductoRepository productoRepository;
    private final SucursalRepository sucursalRepository;
    private final MovimientoService movimientoService;
    private final AlertaService alertaService;
    private final MongoTemplate mongo;
    private final Lookup lookup;
    private final BigDecimal umbral;

    public OrdenCompraService(OrdenCompraRepository ordenRepository, ItemOrdenCompraRepository itemRepository,
                              ProveedorRepository proveedorRepository, ProductoRepository productoRepository,
                              SucursalRepository sucursalRepository, MovimientoService movimientoService,
                              AlertaService alertaService, MongoTemplate mongo, Lookup lookup,
                              @Value("${app.ordenes.umbral-aprobacion}") BigDecimal umbral) {
        this.ordenRepository = ordenRepository;
        this.itemRepository = itemRepository;
        this.proveedorRepository = proveedorRepository;
        this.productoRepository = productoRepository;
        this.sucursalRepository = sucursalRepository;
        this.movimientoService = movimientoService;
        this.alertaService = alertaService;
        this.mongo = mongo;
        this.lookup = lookup;
        this.umbral = umbral;
    }

    public BigDecimal getUmbral() {
        return umbral;
    }

    public List<OrdenCompraResponse> listar(Usuario actor, EstadoOrden estado) {
        Query query = new Query();
        if (estado != null) {
            query.addCriteria(Criteria.where("estado").is(estado));
        }
        if (!AuthContext.esAdmin(actor)) {
            query.addCriteria(Criteria.where("sucursalDestinoId").is(actor.sucursalId));
        }
        query.with(Sort.by(Sort.Direction.DESC, "fecha")).limit(500);
        return toResponses(mongo.find(query, OrdenCompra.class));
    }

    public OrdenCompraResponse obtener(Usuario actor, String id) {
        OrdenCompra o = buscar(id);
        AuthContext.validarAccesoSucursal(actor, o.sucursalDestinoId);
        return toResponses(List.of(o)).get(0);
    }

    public OrdenCompraResponse crear(Usuario actor, OrdenCompraRequest req) {
        Proveedor proveedor = proveedorRepository.findById(req.proveedorId())
                .orElseThrow(() -> ApiException.badRequest("El proveedor indicado no existe"));
        if (!proveedor.activo) {
            throw ApiException.badRequest("El proveedor está dado de baja");
        }
        Sucursal destino = sucursalRepository.findById(req.sucursalDestinoId())
                .orElseThrow(() -> ApiException.badRequest("La sucursal destino no existe"));
        if (!destino.activa) {
            throw ApiException.badRequest("La sucursal destino está dada de baja");
        }

        List<ItemOrdenCompra> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (ItemOrdenRequest ir : req.items()) {
            Producto p = productoRepository.findById(ir.productoId())
                    .orElseThrow(() -> ApiException.badRequest("Uno de los productos no existe"));
            if (!p.activo) {
                throw ApiException.badRequest("El producto \"" + p.nombre + "\" está dado de baja");
            }
            ItemOrdenCompra item = new ItemOrdenCompra();
            item.productoId = p.id;
            item.cantidad = ir.cantidad();
            item.precioUnitario = ir.precioUnitario();
            item.subtotal = ir.precioUnitario().multiply(BigDecimal.valueOf(ir.cantidad()));
            total = total.add(item.subtotal);
            items.add(item);
        }

        OrdenCompra orden = new OrdenCompra();
        orden.proveedorId = proveedor.id;
        orden.sucursalDestinoId = destino.id;
        orden.solicitanteId = actor.id;
        orden.fecha = Instant.now();
        orden.montoTotal = total;
        orden.observaciones = req.observaciones();
        // Regla 8: solo las órdenes que SUPERAN el monto configurado requieren aprobación explícita
        orden.requiereAprobacion = total.compareTo(umbral) > 0;
        orden.estado = orden.requiereAprobacion ? EstadoOrden.PENDIENTE : EstadoOrden.APROBADA;
        orden = ordenRepository.save(orden);
        for (ItemOrdenCompra item : items) {
            item.ordenCompraId = orden.id;
        }
        itemRepository.saveAll(items);

        if (orden.requiereAprobacion) {
            alertaService.alertaAprobacion(orden, proveedor.nombre);
        }
        return toResponses(List.of(orden)).get(0);
    }

    public OrdenCompraResponse aprobar(Usuario actor, String id) {
        OrdenCompra o = buscar(id);
        exigirEstado(o, EstadoOrden.PENDIENTE, "aprobar");
        o.estado = EstadoOrden.APROBADA;
        o.aprobadaPorId = actor.id;
        o.fechaAprobacion = Instant.now();
        ordenRepository.save(o);
        alertaService.resolverAprobacion(o.id);
        return toResponses(List.of(o)).get(0);
    }

    public OrdenCompraResponse rechazar(Usuario actor, String id) {
        OrdenCompra o = buscar(id);
        exigirEstado(o, EstadoOrden.PENDIENTE, "rechazar");
        o.estado = EstadoOrden.RECHAZADA;
        o.aprobadaPorId = actor.id;
        o.fechaAprobacion = Instant.now();
        ordenRepository.save(o);
        alertaService.resolverAprobacion(o.id);
        return toResponses(List.of(o)).get(0);
    }

    public OrdenCompraResponse cancelar(String id) {
        OrdenCompra o = buscar(id);
        if (o.estado != EstadoOrden.PENDIENTE && o.estado != EstadoOrden.APROBADA) {
            throw ApiException.conflict("Solo se pueden cancelar órdenes pendientes o aprobadas");
        }
        o.estado = EstadoOrden.CANCELADA;
        ordenRepository.save(o);
        alertaService.resolverAprobacion(o.id);
        return toResponses(List.of(o)).get(0);
    }

    /** Ingresa la mercadería a la sucursal destino generando movimientos ENTRADA/COMPRA. */
    public OrdenCompraResponse recibir(Usuario actor, String id, RecepcionRequest req) {
        OrdenCompra o = buscar(id);
        AuthContext.validarAccesoSucursal(actor, o.sucursalDestinoId);
        exigirEstado(o, EstadoOrden.APROBADA, "recibir");
        List<ItemOrdenCompra> items = itemRepository.findByOrdenCompraId(o.id);
        Map<String, Producto> productos = lookup.productos(
                items.stream().map(i -> i.productoId).collect(Collectors.toList()));
        Map<String, LocalDate> vencimientos = req == null || req.vencimientos() == null
                ? new HashMap<>() : req.vencimientos();

        // Se valida todo antes de tocar el stock para no dejar recepciones a medias
        for (ItemOrdenCompra item : items) {
            Producto p = productos.get(item.productoId);
            if (p == null || !p.activo) {
                throw ApiException.badRequest("La orden contiene un producto inexistente o dado de baja");
            }
            if (p.perecedero && vencimientos.get(item.productoId) == null) {
                throw ApiException.badRequest("Indicá la fecha de vencimiento de \"" + p.nombre + "\" (producto perecedero)");
            }
        }
        String motivo = "Recepción de orden de compra " + o.id;
        for (ItemOrdenCompra item : items) {
            movimientoService.ejecutar(actor, item.productoId, o.sucursalDestinoId, TipoMovimiento.ENTRADA,
                    SubtipoMovimiento.COMPRA, item.cantidad, motivo, vencimientos.get(item.productoId), null);
        }
        o.estado = EstadoOrden.RECIBIDA;
        ordenRepository.save(o);
        return toResponses(List.of(o)).get(0);
    }

    // ---------- Internos ----------

    private OrdenCompra buscar(String id) {
        return ordenRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Orden de compra no encontrada"));
    }

    private void exigirEstado(OrdenCompra o, EstadoOrden esperado, String accion) {
        if (o.estado != esperado) {
            throw ApiException.conflict("No se puede " + accion + " una orden en estado " + o.estado);
        }
    }

    private List<OrdenCompraResponse> toResponses(List<OrdenCompra> ordenes) {
        List<String> ids = ordenes.stream().map(o -> o.id).collect(Collectors.toList());
        Map<String, List<ItemOrdenCompra>> itemsPorOrden = new HashMap<>();
        List<ItemOrdenCompra> todosItems = ids.isEmpty() ? new ArrayList<>() : itemRepository.findByOrdenCompraIdIn(ids);
        for (ItemOrdenCompra i : todosItems) {
            itemsPorOrden.computeIfAbsent(i.ordenCompraId, k -> new ArrayList<>()).add(i);
        }
        Map<String, Producto> productos = lookup.productos(
                todosItems.stream().map(i -> i.productoId).collect(Collectors.toList()));
        Map<String, Proveedor> proveedores = lookup.proveedores(
                ordenes.stream().map(o -> o.proveedorId).collect(Collectors.toList()));
        Map<String, Sucursal> sucursales = lookup.sucursales(
                ordenes.stream().map(o -> o.sucursalDestinoId).collect(Collectors.toList()));
        List<String> usuarioIds = new ArrayList<>();
        for (OrdenCompra o : ordenes) {
            usuarioIds.add(o.solicitanteId);
            usuarioIds.add(o.aprobadaPorId);
        }
        Map<String, Usuario> usuarios = lookup.usuarios(usuarioIds);

        List<OrdenCompraResponse> resp = new ArrayList<>();
        for (OrdenCompra o : ordenes) {
            List<ItemOrdenResponse> items = new ArrayList<>();
            for (ItemOrdenCompra i : itemsPorOrden.getOrDefault(o.id, new ArrayList<>())) {
                items.add(new ItemOrdenResponse(i.id, i.productoId, Lookup.nombre(productos.get(i.productoId)),
                        i.cantidad, i.precioUnitario, i.subtotal));
            }
            Proveedor prov = proveedores.get(o.proveedorId);
            resp.add(new OrdenCompraResponse(o.id, o.proveedorId, prov == null ? null : prov.nombre,
                    o.sucursalDestinoId, Lookup.nombre(sucursales.get(o.sucursalDestinoId)),
                    o.solicitanteId, Lookup.nombre(usuarios.get(o.solicitanteId)),
                    o.fecha, o.estado, o.montoTotal, o.requiereAprobacion,
                    o.aprobadaPorId, Lookup.nombre(usuarios.get(o.aprobadaPorId)),
                    o.fechaAprobacion, o.observaciones, items));
        }
        return resp;
    }
}
