package com.grupo214.inventario.service;

import com.grupo214.inventario.dto.Dtos.AlertaResponse;
import com.grupo214.inventario.exception.ApiException;
import com.grupo214.inventario.model.Alerta;
import com.grupo214.inventario.model.Enums.TipoAlerta;
import com.grupo214.inventario.model.OrdenCompra;
import com.grupo214.inventario.model.Producto;
import com.grupo214.inventario.model.StockSucursal;
import com.grupo214.inventario.model.Sucursal;
import com.grupo214.inventario.model.Usuario;
import com.grupo214.inventario.repository.AlertaRepository;
import com.grupo214.inventario.repository.StockSucursalRepository;
import com.grupo214.inventario.security.AuthContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Motor de alertas (RF-08, reglas de negocio 4, 5 y 8).
 * Toda alerta se registra en la colección "alerta" antes de intentar el email.
 */
@Service
public class AlertaService {

    private final AlertaRepository alertaRepository;
    private final StockSucursalRepository stockRepository;
    private final NotificacionService notificacionService;
    private final MongoTemplate mongo;
    private final Lookup lookup;
    private final int diasVencimiento;

    public AlertaService(AlertaRepository alertaRepository, StockSucursalRepository stockRepository,
                         NotificacionService notificacionService, MongoTemplate mongo, Lookup lookup,
                         @Value("${app.alertas.dias-vencimiento}") int diasVencimiento) {
        this.alertaRepository = alertaRepository;
        this.stockRepository = stockRepository;
        this.notificacionService = notificacionService;
        this.mongo = mongo;
        this.lookup = lookup;
        this.diasVencimiento = diasVencimiento;
    }

    // ---------- Stock mínimo ----------

    /**
     * Regla 4: si el stock queda igual o por debajo del mínimo configurado (> 0) se genera
     * una alerta (una sola abierta por producto/sucursal). Si se repone por encima del
     * mínimo, las alertas abiertas se resuelven automáticamente.
     */
    public void evaluarStockMinimo(StockSucursal stock) {
        if (stock == null) {
            return;
        }
        List<Alerta> abiertas = alertaRepository.findByTipoAndProductoIdAndSucursalIdAndResueltaFalse(
                TipoAlerta.STOCK_MINIMO, stock.productoId, stock.sucursalId);
        boolean bajoMinimo = stock.stockMinimo > 0 && stock.cantidadActual <= stock.stockMinimo;
        if (bajoMinimo) {
            if (abiertas.isEmpty()) {
                Producto p = lookup.productos(List.of(stock.productoId)).get(stock.productoId);
                Sucursal s = lookup.sucursales(List.of(stock.sucursalId)).get(stock.sucursalId);
                String mensaje = "El producto \"" + Lookup.nombre(p) + "\" en " + Lookup.nombre(s)
                        + " tiene stock " + stock.cantidadActual + " (mínimo configurado: " + stock.stockMinimo + ").";
                crear(TipoAlerta.STOCK_MINIMO, stock.productoId, stock.sucursalId, null, mensaje);
            }
        } else {
            resolverTodas(abiertas);
        }
    }

    // ---------- Vencimientos ----------

    /** Regla 5: alerta cuando faltan N días (o menos) para el vencimiento. Devuelve alertas creadas. */
    public int generarAlertasVencimiento() {
        LocalDate limite = LocalDate.now(Lookup.ZONA).plusDays(diasVencimiento);
        List<StockSucursal> candidatos = stockRepository
                .findByFechaVencimientoLessThanEqualAndCantidadActualGreaterThan(limite, 0);
        Map<String, Producto> productos = lookup.productos(
                candidatos.stream().map(s -> s.productoId).collect(Collectors.toList()));
        Map<String, Sucursal> sucursales = lookup.sucursales(
                candidatos.stream().map(s -> s.sucursalId).collect(Collectors.toList()));
        int creadas = 0;
        LocalDate hoy = LocalDate.now(Lookup.ZONA);
        for (StockSucursal s : candidatos) {
            Producto p = productos.get(s.productoId);
            if (p == null || !p.perecedero) {
                continue;
            }
            List<Alerta> abiertas = alertaRepository.findByTipoAndProductoIdAndSucursalIdAndResueltaFalse(
                    TipoAlerta.VENCIMIENTO_PROXIMO, s.productoId, s.sucursalId);
            if (!abiertas.isEmpty()) {
                continue;
            }
            long dias = ChronoUnit.DAYS.between(hoy, s.fechaVencimiento);
            String cuando = dias < 0 ? "venció hace " + (-dias) + " día(s)"
                    : dias == 0 ? "vence hoy" : "vence en " + dias + " día(s)";
            String mensaje = "El producto \"" + p.nombre + "\" en " + Lookup.nombre(sucursales.get(s.sucursalId))
                    + " " + cuando + " (" + s.fechaVencimiento + "). Unidades en stock: " + s.cantidadActual + ".";
            crear(TipoAlerta.VENCIMIENTO_PROXIMO, s.productoId, s.sucursalId, null, mensaje);
            creadas++;
        }
        return creadas;
    }

    // ---------- Aprobación de montos ----------

    public void alertaAprobacion(OrdenCompra orden, String proveedorNombre) {
        String mensaje = "La orden de compra a " + proveedorNombre + " por $" + orden.montoTotal
                + " supera el monto configurado y requiere aprobación del administrador central.";
        crear(TipoAlerta.APROBACION_MONTO, null, orden.sucursalDestinoId, orden.id, mensaje);
    }

    public void resolverAprobacion(String ordenId) {
        resolverTodas(alertaRepository.findByTipoAndOrdenCompraIdAndResueltaFalse(TipoAlerta.APROBACION_MONTO, ordenId));
    }

    // ---------- Consulta ----------

    public List<AlertaResponse> listar(Usuario actor, Boolean resuelta, String sucursalId, TipoAlerta tipo) {
        Query query = new Query();
        if (resuelta != null) {
            query.addCriteria(Criteria.where("resuelta").is(resuelta));
        }
        boolean admin = AuthContext.esAdmin(actor);
        if (!admin) {
            // Regla 7: el encargado solo ve las alertas de su sucursal (y no las de aprobación de montos)
            if (tipo == TipoAlerta.APROBACION_MONTO) {
                return new ArrayList<>();
            }
            query.addCriteria(Criteria.where("sucursalId").is(actor.sucursalId));
        } else if (sucursalId != null && !sucursalId.isBlank()) {
            query.addCriteria(Criteria.where("sucursalId").is(sucursalId));
        }
        if (tipo != null) {
            query.addCriteria(Criteria.where("tipo").is(tipo));
        } else if (!admin) {
            query.addCriteria(Criteria.where("tipo").ne(TipoAlerta.APROBACION_MONTO));
        }
        query.with(Sort.by(Sort.Direction.DESC, "fechaGeneracion")).limit(500);
        List<Alerta> alertas = mongo.find(query, Alerta.class);
        Map<String, Producto> productos = lookup.productos(
                alertas.stream().map(a -> a.productoId).collect(Collectors.toList()));
        Map<String, Sucursal> sucursales = lookup.sucursales(
                alertas.stream().map(a -> a.sucursalId).collect(Collectors.toList()));
        List<AlertaResponse> resp = new ArrayList<>();
        for (Alerta a : alertas) {
            resp.add(toResponse(a, productos.get(a.productoId), sucursales.get(a.sucursalId)));
        }
        return resp;
    }

    /** Resolución manual (la condición ya fue subsanada o se tomó acción). */
    public AlertaResponse resolver(Usuario actor, String id) {
        Alerta a = alertaRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Alerta no encontrada"));
        if (!AuthContext.esAdmin(actor)) {
            AuthContext.validarAccesoSucursal(actor, a.sucursalId);
            if (a.tipo == TipoAlerta.APROBACION_MONTO) {
                throw ApiException.forbidden("No tenés permisos sobre esta alerta");
            }
        }
        a.resuelta = true;
        alertaRepository.save(a);
        Producto p = a.productoId == null ? null : lookup.productos(List.of(a.productoId)).get(a.productoId);
        Sucursal s = a.sucursalId == null ? null : lookup.sucursales(List.of(a.sucursalId)).get(a.sucursalId);
        return toResponse(a, p, s);
    }

    // ---------- Internos ----------

    private void crear(TipoAlerta tipo, String productoId, String sucursalId, String ordenId, String mensaje) {
        Alerta a = new Alerta();
        a.tipo = tipo;
        a.productoId = productoId;
        a.sucursalId = sucursalId;
        a.ordenCompraId = ordenId;
        a.mensaje = mensaje;
        a.fechaGeneracion = Instant.now();
        a.notificada = false;
        a.resuelta = false;
        a = alertaRepository.save(a);
        notificacionService.enviarAlertaAsync(a.id);
    }

    private void resolverTodas(List<Alerta> alertas) {
        for (Alerta a : alertas) {
            a.resuelta = true;
        }
        if (!alertas.isEmpty()) {
            alertaRepository.saveAll(alertas);
        }
    }

    private AlertaResponse toResponse(Alerta a, Producto p, Sucursal s) {
        return new AlertaResponse(a.id, a.tipo, a.productoId, Lookup.nombre(p), a.sucursalId, Lookup.nombre(s),
                a.ordenCompraId, a.mensaje, a.fechaGeneracion, a.notificada, a.fechaNotificacion, a.resuelta);
    }
}
