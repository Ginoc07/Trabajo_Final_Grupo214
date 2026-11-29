package com.grupo214.inventario.service;

import com.grupo214.inventario.dto.Dtos.MovimientoRequest;
import com.grupo214.inventario.dto.Dtos.MovimientoResponse;
import com.grupo214.inventario.dto.Dtos.TransferenciaRequest;
import com.grupo214.inventario.exception.ApiException;
import com.grupo214.inventario.model.Enums.SubtipoMovimiento;
import com.grupo214.inventario.model.Enums.TipoMovimiento;
import com.grupo214.inventario.model.MovimientoStock;
import com.grupo214.inventario.model.Producto;
import com.grupo214.inventario.model.StockSucursal;
import com.grupo214.inventario.model.Sucursal;
import com.grupo214.inventario.model.Usuario;
import com.grupo214.inventario.repository.MovimientoStockRepository;
import com.grupo214.inventario.repository.ProductoRepository;
import com.grupo214.inventario.repository.StockSucursalRepository;
import com.grupo214.inventario.repository.SucursalRepository;
import com.grupo214.inventario.security.AuthContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Registro de movimientos de stock (RF-04, RF-05, RF-10).
 *
 * Reglas aplicadas: 1 (stock nunca negativo), 2 (perecederos requieren vencimiento),
 * 4 (alerta de stock mínimo), 6 (trazabilidad / inmutabilidad), 7 (alcance por sucursal)
 * y 9 (el stock solo cambia mediante movimientos).
 *
 * La actualización de stock_sucursal es atómica (findAndModify con condición cantidad >= solicitada),
 * por lo que dos sucursales/usuarios concurrentes no pueden dejar el stock negativo (RNF-02).
 */
@Service
public class MovimientoService {

    private static final Set<SubtipoMovimiento> SUBTIPOS_ENTRADA = EnumSet.of(
            SubtipoMovimiento.COMPRA, SubtipoMovimiento.TRANSFERENCIA,
            SubtipoMovimiento.DEVOLUCION, SubtipoMovimiento.AJUSTE);
    private static final Set<SubtipoMovimiento> SUBTIPOS_SALIDA = EnumSet.of(
            SubtipoMovimiento.VENTA, SubtipoMovimiento.TRANSFERENCIA, SubtipoMovimiento.MERMA,
            SubtipoMovimiento.VENCIMIENTO, SubtipoMovimiento.AJUSTE);

    private final MongoTemplate mongo;
    private final StockSucursalRepository stockRepository;
    private final MovimientoStockRepository movimientoRepository;
    private final ProductoRepository productoRepository;
    private final SucursalRepository sucursalRepository;
    private final AlertaService alertaService;
    private final Lookup lookup;

    public MovimientoService(MongoTemplate mongo, StockSucursalRepository stockRepository,
                             MovimientoStockRepository movimientoRepository, ProductoRepository productoRepository,
                             SucursalRepository sucursalRepository, AlertaService alertaService, Lookup lookup) {
        this.mongo = mongo;
        this.stockRepository = stockRepository;
        this.movimientoRepository = movimientoRepository;
        this.productoRepository = productoRepository;
        this.sucursalRepository = sucursalRepository;
        this.alertaService = alertaService;
        this.lookup = lookup;
    }

    // ---------- API usada por los controladores ----------

    public MovimientoResponse registrar(Usuario actor, MovimientoRequest req) {
        String sucursalId = resolverSucursal(actor, req.sucursalId());
        MovimientoStock m = ejecutar(actor, req.productoId(), sucursalId, req.tipo(), req.subtipo(),
                req.cantidad(), req.motivo(), req.fechaVencimiento(), null);
        return toResponses(List.of(m)).get(0);
    }

    /** Transferencia entre sucursales: una SALIDA en el origen y una ENTRADA en el destino. */
    public List<MovimientoResponse> transferir(Usuario actor, TransferenciaRequest req) {
        if (req.sucursalOrigenId().equals(req.sucursalDestinoId())) {
            throw ApiException.badRequest("La sucursal de origen y destino deben ser distintas");
        }
        AuthContext.validarAccesoSucursal(actor, req.sucursalOrigenId());
        Producto p = buscarProductoActivo(req.productoId());
        Sucursal destino = buscarSucursalActiva(req.sucursalDestinoId());
        Sucursal origen = buscarSucursalActiva(req.sucursalOrigenId());

        // El vencimiento viaja con la mercadería: por defecto el del origen
        LocalDate vencimiento = req.fechaVencimiento();
        if (p.perecedero && vencimiento == null) {
            vencimiento = stockRepository.findByProductoIdAndSucursalId(p.id, origen.id)
                    .map(s -> s.fechaVencimiento).orElse(null);
        }
        if (p.perecedero && vencimiento == null) {
            boolean destinoTieneFecha = stockRepository.findByProductoIdAndSucursalId(p.id, destino.id)
                    .map(s -> s.fechaVencimiento != null).orElse(false);
            if (!destinoTieneFecha) {
                throw ApiException.badRequest("Producto perecedero: indicá la fecha de vencimiento");
            }
        }

        String motivoSalida = textoMotivo(req.motivo(), "Transferencia a " + destino.nombre);
        String motivoEntrada = textoMotivo(req.motivo(), "Transferencia desde " + origen.nombre);

        MovimientoStock salida = ejecutar(actor, p.id, origen.id, TipoMovimiento.SALIDA,
                SubtipoMovimiento.TRANSFERENCIA, req.cantidad(), motivoSalida, null, null);
        MovimientoStock entrada;
        try {
            entrada = ejecutar(actor, p.id, destino.id, TipoMovimiento.ENTRADA,
                    SubtipoMovimiento.TRANSFERENCIA, req.cantidad(), motivoEntrada, vencimiento, null);
        } catch (RuntimeException e) {
            // Compensación: se revierte la salida del origen con un ajuste inverso
            ejecutar(actor, p.id, origen.id, TipoMovimiento.ENTRADA, SubtipoMovimiento.AJUSTE,
                    req.cantidad(), "Reversión automática de transferencia fallida", null, salida.id);
            throw e;
        }
        return toResponses(List.of(salida, entrada));
    }

    /** Regla 6: los movimientos no se eliminan; se anulan con un ajuste inverso. */
    public MovimientoResponse anular(Usuario actor, String movimientoId, String motivo) {
        MovimientoStock original = movimientoRepository.findById(movimientoId)
                .orElseThrow(() -> ApiException.notFound("Movimiento no encontrado"));
        AuthContext.validarAccesoSucursal(actor, original.sucursalId);
        if (original.movimientoOrigenId != null) {
            throw ApiException.badRequest("No se puede anular un ajuste de anulación");
        }
        if (movimientoRepository.findByMovimientoOrigenId(original.id).isPresent()) {
            throw ApiException.conflict("El movimiento ya fue anulado");
        }
        TipoMovimiento inverso = original.tipo == TipoMovimiento.ENTRADA ? TipoMovimiento.SALIDA : TipoMovimiento.ENTRADA;
        String texto = textoMotivo(motivo, "Anulación de movimiento");
        MovimientoStock ajuste = ejecutar(actor, original.productoId, original.sucursalId, inverso,
                SubtipoMovimiento.AJUSTE, original.cantidad, texto, null, original.id);
        return toResponses(List.of(ajuste)).get(0);
    }

    public List<MovimientoResponse> listar(Usuario actor, String sucursalId, String productoId, TipoMovimiento tipo,
                                           LocalDate desde, LocalDate hasta, int limite) {
        Query query = new Query();
        if (AuthContext.esAdmin(actor)) {
            if (sucursalId != null && !sucursalId.isBlank()) {
                query.addCriteria(Criteria.where("sucursalId").is(sucursalId));
            }
        } else {
            query.addCriteria(Criteria.where("sucursalId").is(actor.sucursalId));
        }
        if (productoId != null && !productoId.isBlank()) {
            query.addCriteria(Criteria.where("productoId").is(productoId));
        }
        if (tipo != null) {
            query.addCriteria(Criteria.where("tipo").is(tipo));
        }
        if (desde != null || hasta != null) {
            Criteria fecha = Criteria.where("fecha");
            if (desde != null) {
                fecha = fecha.gte(desde.atStartOfDay(Lookup.ZONA).toInstant());
            }
            if (hasta != null) {
                fecha = fecha.lt(hasta.plusDays(1).atStartOfDay(Lookup.ZONA).toInstant());
            }
            query.addCriteria(fecha);
        }
        int max = Math.min(Math.max(limite, 1), 1000);
        query.with(Sort.by(Sort.Direction.DESC, "fecha")).limit(max);
        return toResponses(mongo.find(query, MovimientoStock.class));
    }

    // ---------- Núcleo (también usado por órdenes de compra y datos de ejemplo) ----------

    public MovimientoStock ejecutar(Usuario actor, String productoId, String sucursalId, TipoMovimiento tipo,
                                    SubtipoMovimiento subtipo, int cantidad, String motivo,
                                    LocalDate fechaVencimiento, String movimientoOrigenId) {
        if (cantidad < 1) {
            throw ApiException.badRequest("La cantidad debe ser mayor a cero");
        }
        validarSubtipo(tipo, subtipo);
        AuthContext.validarAccesoSucursal(actor, sucursalId);
        Producto producto = buscarProductoActivo(productoId);
        Sucursal sucursal = buscarSucursalActiva(sucursalId);

        LocalDate vencimiento = null;
        if (tipo == TipoMovimiento.ENTRADA && producto.perecedero && subtipo != SubtipoMovimiento.AJUSTE) {
            boolean stockYaTieneFecha = stockRepository.findByProductoIdAndSucursalId(productoId, sucursalId)
                    .map(s -> s.fechaVencimiento != null).orElse(false);
            if (fechaVencimiento == null && !stockYaTieneFecha) {
                throw ApiException.badRequest("\"" + producto.nombre + "\" es perecedero: la fecha de vencimiento es obligatoria");
            }
            if (fechaVencimiento != null && fechaVencimiento.isBefore(LocalDate.now(Lookup.ZONA))) {
                throw ApiException.badRequest("La fecha de vencimiento no puede ser anterior a hoy");
            }
            vencimiento = fechaVencimiento;
        }

        aplicarStock(producto, sucursal, tipo, cantidad, vencimiento);

        MovimientoStock m = new MovimientoStock();
        m.productoId = productoId;
        m.sucursalId = sucursalId;
        m.usuarioId = actor.id;
        m.tipo = tipo;
        m.subtipo = subtipo;
        m.cantidad = cantidad;
        m.motivo = motivo;
        m.movimientoOrigenId = movimientoOrigenId;
        m.fecha = Instant.now();
        try {
            m = movimientoRepository.save(m);
        } catch (RuntimeException e) {
            // Si no se pudo registrar el movimiento, se deshace el cambio de stock
            revertirStock(productoId, sucursalId, tipo, cantidad);
            throw e;
        }

        StockSucursal actual = stockRepository.findByProductoIdAndSucursalId(productoId, sucursalId).orElse(null);
        alertaService.evaluarStockMinimo(actual);
        return m;
    }

    // ---------- Internos ----------

    private void aplicarStock(Producto producto, Sucursal sucursal, TipoMovimiento tipo, int cantidad,
                              LocalDate vencimiento) {
        Query query = new Query(Criteria.where("productoId").is(producto.id).and("sucursalId").is(sucursal.id));
        Instant ahora = Instant.now();
        if (tipo == TipoMovimiento.SALIDA) {
            // Regla 1: la condición cantidadActual >= cantidad se evalúa de forma atómica en la base
            query.addCriteria(Criteria.where("cantidadActual").gte(cantidad));
            Update update = new Update().inc("cantidadActual", -cantidad).set("fechaActualizacion", ahora);
            StockSucursal res = mongo.findAndModify(query, update,
                    FindAndModifyOptions.options().returnNew(true), StockSucursal.class);
            if (res == null) {
                int disponible = stockRepository.findByProductoIdAndSucursalId(producto.id, sucursal.id)
                        .map(s -> s.cantidadActual).orElse(0);
                throw ApiException.badRequest("Stock insuficiente de \"" + producto.nombre + "\" en "
                        + sucursal.nombre + ": disponible " + disponible + ", solicitado " + cantidad);
            }
            return;
        }
        Update update = new Update().inc("cantidadActual", cantidad).set("fechaActualizacion", ahora)
                .setOnInsert("stockMinimo", 0);
        FindAndModifyOptions options = FindAndModifyOptions.options().upsert(true).returnNew(false);
        StockSucursal anterior;
        try {
            anterior = mongo.findAndModify(query, update, options, StockSucursal.class);
        } catch (DuplicateKeyException e) {
            anterior = mongo.findAndModify(query, update, options, StockSucursal.class);
        }
        if (vencimiento != null) {
            actualizarVencimiento(producto.id, sucursal.id, vencimiento, anterior);
        }
    }

    /**
     * Se conserva la fecha de vencimiento más próxima del stock existente (criterio FEFO).
     * Si el stock estaba en cero, la nueva fecha reemplaza a la anterior.
     */
    private void actualizarVencimiento(String productoId, String sucursalId, LocalDate nueva, StockSucursal anterior) {
        boolean reemplazar = anterior == null || anterior.cantidadActual <= 0
                || anterior.fechaVencimiento == null || nueva.isBefore(anterior.fechaVencimiento);
        if (reemplazar) {
            Query q = new Query(Criteria.where("productoId").is(productoId).and("sucursalId").is(sucursalId));
            mongo.updateFirst(q, new Update().set("fechaVencimiento", nueva), StockSucursal.class);
        }
    }

    private void revertirStock(String productoId, String sucursalId, TipoMovimiento tipo, int cantidad) {
        int delta = tipo == TipoMovimiento.ENTRADA ? -cantidad : cantidad;
        Query q = new Query(Criteria.where("productoId").is(productoId).and("sucursalId").is(sucursalId));
        mongo.updateFirst(q, new Update().inc("cantidadActual", delta), StockSucursal.class);
    }

    private String resolverSucursal(Usuario actor, String sucursalIdSolicitada) {
        if (AuthContext.esAdmin(actor)) {
            if (sucursalIdSolicitada == null || sucursalIdSolicitada.isBlank()) {
                throw ApiException.badRequest("Indicá la sucursal sobre la que se registra el movimiento");
            }
            return sucursalIdSolicitada;
        }
        if (sucursalIdSolicitada != null && !sucursalIdSolicitada.isBlank()) {
            AuthContext.validarAccesoSucursal(actor, sucursalIdSolicitada);
        }
        return actor.sucursalId;
    }

    private void validarSubtipo(TipoMovimiento tipo, SubtipoMovimiento subtipo) {
        Set<SubtipoMovimiento> permitidos = tipo == TipoMovimiento.ENTRADA ? SUBTIPOS_ENTRADA : SUBTIPOS_SALIDA;
        if (!permitidos.contains(subtipo)) {
            throw ApiException.badRequest("El motivo " + subtipo + " no es válido para una " + tipo);
        }
    }

    private Producto buscarProductoActivo(String id) {
        Producto p = productoRepository.findById(id)
                .orElseThrow(() -> ApiException.badRequest("El producto indicado no existe"));
        if (!p.activo) {
            throw ApiException.badRequest("El producto \"" + p.nombre + "\" está dado de baja");
        }
        return p;
    }

    private Sucursal buscarSucursalActiva(String id) {
        Sucursal s = sucursalRepository.findById(id)
                .orElseThrow(() -> ApiException.badRequest("La sucursal indicada no existe"));
        if (!s.activa) {
            throw ApiException.badRequest("La sucursal \"" + s.nombre + "\" está dada de baja");
        }
        return s;
    }

    private static String textoMotivo(String motivo, String porDefecto) {
        return motivo == null || motivo.isBlank() ? porDefecto : motivo.trim();
    }

    private List<MovimientoResponse> toResponses(List<MovimientoStock> movimientos) {
        Map<String, Producto> productos = lookup.productos(
                movimientos.stream().map(m -> m.productoId).collect(Collectors.toList()));
        Map<String, Sucursal> sucursales = lookup.sucursales(
                movimientos.stream().map(m -> m.sucursalId).collect(Collectors.toList()));
        Map<String, Usuario> usuarios = lookup.usuarios(
                movimientos.stream().map(m -> m.usuarioId).collect(Collectors.toList()));
        Set<String> anulados = new HashSet<>();
        List<String> ids = movimientos.stream().map(m -> m.id).collect(Collectors.toList());
        if (!ids.isEmpty()) {
            movimientoRepository.findByMovimientoOrigenIdIn(ids).forEach(a -> anulados.add(a.movimientoOrigenId));
        }
        List<MovimientoResponse> resp = new ArrayList<>();
        for (MovimientoStock m : movimientos) {
            resp.add(new MovimientoResponse(m.id, m.productoId, Lookup.nombre(productos.get(m.productoId)),
                    m.sucursalId, Lookup.nombre(sucursales.get(m.sucursalId)),
                    m.usuarioId, Lookup.nombre(usuarios.get(m.usuarioId)),
                    m.tipo, m.subtipo, m.cantidad, m.motivo, m.movimientoOrigenId,
                    anulados.contains(m.id), m.fecha));
        }
        return resp;
    }
}
