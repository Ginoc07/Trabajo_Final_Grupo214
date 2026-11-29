package com.grupo214.inventario.service;

import com.grupo214.inventario.dto.Dtos.ProductoRequest;
import com.grupo214.inventario.dto.Dtos.ProductoResponse;
import com.grupo214.inventario.exception.ApiException;
import com.grupo214.inventario.model.Categoria;
import com.grupo214.inventario.model.Producto;
import com.grupo214.inventario.repository.CategoriaRepository;
import com.grupo214.inventario.repository.ProductoRepository;
import com.grupo214.inventario.repository.StockSucursalRepository;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final StockSucursalRepository stockRepository;
    private final MongoTemplate mongo;
    private final Lookup lookup;

    public ProductoService(ProductoRepository productoRepository, CategoriaRepository categoriaRepository,
                           StockSucursalRepository stockRepository, MongoTemplate mongo, Lookup lookup) {
        this.productoRepository = productoRepository;
        this.categoriaRepository = categoriaRepository;
        this.stockRepository = stockRepository;
        this.mongo = mongo;
        this.lookup = lookup;
    }

    public List<ProductoResponse> listar(String texto, String categoriaId, boolean incluirInactivos) {
        Query query = new Query();
        if (!incluirInactivos) {
            query.addCriteria(Criteria.where("activo").is(true));
        }
        if (categoriaId != null && !categoriaId.isBlank()) {
            query.addCriteria(Criteria.where("categoriaId").is(categoriaId));
        }
        if (texto != null && !texto.isBlank()) {
            query.addCriteria(Criteria.where("nombre").regex(Pattern.quote(texto.trim()), "i"));
        }
        query.with(Sort.by("nombre"));
        List<Producto> productos = mongo.find(query, Producto.class);
        Map<String, Categoria> categorias = lookup.categorias(
                productos.stream().map(p -> p.categoriaId).collect(Collectors.toList()));
        List<ProductoResponse> resp = new ArrayList<>();
        for (Producto p : productos) {
            resp.add(toResponse(p, categorias.get(p.categoriaId)));
        }
        return resp;
    }

    public ProductoResponse obtener(String id) {
        Producto p = buscar(id);
        return toResponse(p, categoriaRepository.findById(p.categoriaId).orElse(null));
    }

    public ProductoResponse crear(ProductoRequest req) {
        Producto p = new Producto();
        p.fechaCreacion = Instant.now();
        p.fechaActualizacion = p.fechaCreacion;
        Categoria c = aplicar(p, req);
        return toResponse(productoRepository.save(p), c);
    }

    public ProductoResponse actualizar(String id, ProductoRequest req) {
        Producto p = buscar(id);
        p.fechaActualizacion = Instant.now();
        Categoria c = aplicar(p, req);
        return toResponse(productoRepository.save(p), c);
    }

    /** Baja lógica: el producto se conserva para mantener la trazabilidad de los movimientos. */
    public void desactivar(String id) {
        Producto p = buscar(id);
        for (var stock : stockRepository.findByProductoId(p.id)) {
            if (stock.cantidadActual > 0) {
                throw ApiException.conflict("No se puede dar de baja: todavía hay stock de este producto en alguna sucursal");
            }
        }
        p.activo = false;
        p.fechaActualizacion = Instant.now();
        productoRepository.save(p);
    }

    public ProductoResponse reactivar(String id) {
        Producto p = buscar(id);
        p.activo = true;
        p.fechaActualizacion = Instant.now();
        return toResponse(productoRepository.save(p), categoriaRepository.findById(p.categoriaId).orElse(null));
    }

    /** Regla de negocio 2: el producto pertenece a una categoría y debe cumplir sus atributos esperados. */
    private Categoria aplicar(Producto p, ProductoRequest req) {
        Categoria c = categoriaRepository.findById(req.categoriaId())
                .orElseThrow(() -> ApiException.badRequest("La categoría indicada no existe"));
        Map<String, Object> atributos = new LinkedHashMap<>();
        if (req.atributosVariables() != null) {
            atributos.putAll(req.atributosVariables());
        }
        for (String esperado : c.atributosEsperados) {
            Object valor = atributos.get(esperado);
            if (valor == null || valor.toString().isBlank()) {
                throw ApiException.badRequest("La categoría \"" + c.nombre + "\" requiere el atributo \"" + esperado + "\"");
            }
        }
        p.nombre = req.nombre().trim();
        p.descripcion = req.descripcion();
        p.categoriaId = c.id;
        p.unidadMedida = req.unidadMedida().trim();
        p.precio = req.precio();
        p.perecedero = req.perecedero();
        p.atributosVariables = atributos;
        return c;
    }

    private Producto buscar(String id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Producto no encontrado"));
    }

    private ProductoResponse toResponse(Producto p, Categoria c) {
        return new ProductoResponse(p.id, p.nombre, p.descripcion, p.categoriaId,
                c == null ? null : c.nombre, p.unidadMedida, p.precio, p.perecedero,
                p.atributosVariables, p.activo, p.fechaCreacion, p.fechaActualizacion);
    }
}
