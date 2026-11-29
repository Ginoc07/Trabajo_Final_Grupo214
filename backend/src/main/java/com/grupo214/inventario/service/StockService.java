package com.grupo214.inventario.service;

import com.grupo214.inventario.dto.Dtos.StockMinimoRequest;
import com.grupo214.inventario.dto.Dtos.StockResponse;
import com.grupo214.inventario.exception.ApiException;
import com.grupo214.inventario.model.Categoria;
import com.grupo214.inventario.model.Producto;
import com.grupo214.inventario.model.StockSucursal;
import com.grupo214.inventario.model.Sucursal;
import com.grupo214.inventario.model.Usuario;
import com.grupo214.inventario.repository.ProductoRepository;
import com.grupo214.inventario.repository.StockSucursalRepository;
import com.grupo214.inventario.repository.SucursalRepository;
import com.grupo214.inventario.security.AuthContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Consulta y configuración del stock por sucursal (RF-06, RF-07).
 * Regla 9: el stock nunca se edita directamente; las cantidades solo cambian vía movimientos.
 */
@Service
public class StockService {

    private final StockSucursalRepository stockRepository;
    private final ProductoRepository productoRepository;
    private final SucursalRepository sucursalRepository;
    private final AlertaService alertaService;
    private final MongoTemplate mongo;
    private final Lookup lookup;

    public StockService(StockSucursalRepository stockRepository, ProductoRepository productoRepository,
                        SucursalRepository sucursalRepository, AlertaService alertaService,
                        MongoTemplate mongo, Lookup lookup) {
        this.stockRepository = stockRepository;
        this.productoRepository = productoRepository;
        this.sucursalRepository = sucursalRepository;
        this.alertaService = alertaService;
        this.mongo = mongo;
        this.lookup = lookup;
    }

    /**
     * Con sucursalId: devuelve todo el catálogo activo con su stock en esa sucursal (0 si no hay registro).
     * Sin sucursalId (solo administrador): devuelve los registros de stock de todas las sucursales.
     */
    public List<StockResponse> listar(Usuario actor, String sucursalId, String productoId,
                                      boolean soloBajoMinimo, String texto) {
        String sucursal = AuthContext.esAdmin(actor) ? sucursalId : actor.sucursalId;
        if (sucursal != null && sucursal.isBlank()) {
            sucursal = null;
        }
        String filtro = texto == null ? "" : texto.trim().toLowerCase();
        List<StockResponse> resultado = new ArrayList<>();

        if (sucursal != null) {
            Sucursal suc = sucursalRepository.findById(sucursal)
                    .orElseThrow(() -> ApiException.notFound("Sucursal no encontrada"));
            Map<String, StockSucursal> porProducto = new HashMap<>();
            for (StockSucursal s : stockRepository.findBySucursalId(sucursal)) {
                porProducto.put(s.productoId, s);
            }
            List<Producto> productos = productoRepository.findByActivoTrue();
            Map<String, Categoria> categorias = lookup.categorias(
                    productos.stream().map(p -> p.categoriaId).collect(Collectors.toList()));
            for (Producto p : productos) {
                if (productoId != null && !productoId.isBlank() && !p.id.equals(productoId)) {
                    continue;
                }
                if (!filtro.isEmpty() && !p.nombre.toLowerCase().contains(filtro)) {
                    continue;
                }
                resultado.add(toResponse(porProducto.get(p.id), p, categorias.get(p.categoriaId), suc, p.id, suc.id));
            }
        } else {
            List<StockSucursal> docs = (productoId != null && !productoId.isBlank())
                    ? stockRepository.findByProductoId(productoId)
                    : stockRepository.findAll();
            Map<String, Producto> productos = lookup.productos(
                    docs.stream().map(d -> d.productoId).collect(Collectors.toList()));
            Map<String, Sucursal> sucursales = lookup.sucursales(
                    docs.stream().map(d -> d.sucursalId).collect(Collectors.toList()));
            Map<String, Categoria> categorias = lookup.categorias(
                    productos.values().stream().map(p -> p.categoriaId).collect(Collectors.toList()));
            for (StockSucursal d : docs) {
                Producto p = productos.get(d.productoId);
                if (p == null) {
                    continue;
                }
                if (!filtro.isEmpty() && !p.nombre.toLowerCase().contains(filtro)) {
                    continue;
                }
                resultado.add(toResponse(d, p, categorias.get(p.categoriaId), sucursales.get(d.sucursalId),
                        d.productoId, d.sucursalId));
            }
        }

        if (soloBajoMinimo) {
            resultado = resultado.stream().filter(StockResponse::bajoMinimo).collect(Collectors.toList());
        }
        resultado.sort(Comparator.comparing(StockResponse::productoNombre, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(r -> r.sucursalNombre() == null ? "" : r.sucursalNombre(), String.CASE_INSENSITIVE_ORDER));
        return resultado;
    }

    /** RF-07: configura el stock mínimo de un producto en una sucursal (solo administrador central). */
    public StockResponse configurarMinimo(StockMinimoRequest req) {
        Producto p = productoRepository.findById(req.productoId())
                .orElseThrow(() -> ApiException.badRequest("El producto indicado no existe"));
        Sucursal s = sucursalRepository.findById(req.sucursalId())
                .orElseThrow(() -> ApiException.badRequest("La sucursal indicada no existe"));
        Query query = new Query(Criteria.where("productoId").is(p.id).and("sucursalId").is(s.id));
        Update update = new Update()
                .set("stockMinimo", req.stockMinimo())
                .set("fechaActualizacion", Instant.now())
                .setOnInsert("cantidadActual", 0);
        FindAndModifyOptions options = FindAndModifyOptions.options().upsert(true).returnNew(true);
        StockSucursal stock;
        try {
            stock = mongo.findAndModify(query, update, options, StockSucursal.class);
        } catch (DuplicateKeyException e) {
            // Dos upserts simultáneos: el segundo ya encuentra el documento creado por el primero
            stock = mongo.findAndModify(query, update, options, StockSucursal.class);
        }
        alertaService.evaluarStockMinimo(stock);
        Categoria c = lookup.categorias(List.of(p.categoriaId)).get(p.categoriaId);
        return toResponse(stock, p, c, s, p.id, s.id);
    }

    private StockResponse toResponse(StockSucursal st, Producto p, Categoria c, Sucursal s,
                                     String productoId, String sucursalId) {
        int cantidad = st == null ? 0 : st.cantidadActual;
        int minimo = st == null ? 0 : st.stockMinimo;
        return new StockResponse(
                st == null ? null : st.id,
                productoId, p.nombre, c == null ? null : c.nombre, p.unidadMedida, p.perecedero,
                sucursalId, s == null ? null : s.nombre,
                cantidad, minimo, minimo > 0 && cantidad <= minimo,
                st == null ? null : st.fechaVencimiento,
                st == null ? null : st.fechaActualizacion);
    }
}
