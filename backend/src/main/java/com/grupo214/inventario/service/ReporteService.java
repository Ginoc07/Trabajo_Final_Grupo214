package com.grupo214.inventario.service;

import com.grupo214.inventario.dto.Dtos.ConsolidadoItem;
import com.grupo214.inventario.dto.Dtos.DashboardResponse;
import com.grupo214.inventario.dto.Dtos.ResumenMovimientos;
import com.grupo214.inventario.dto.Dtos.ResumenSubtipo;
import com.grupo214.inventario.dto.Dtos.ResumenSucursal;
import com.grupo214.inventario.dto.Dtos.StockPorSucursal;
import com.grupo214.inventario.dto.Dtos.VencimientoItem;
import com.grupo214.inventario.model.Categoria;
import com.grupo214.inventario.model.Enums.EstadoOrden;
import com.grupo214.inventario.model.Enums.SubtipoMovimiento;
import com.grupo214.inventario.model.Enums.TipoAlerta;
import com.grupo214.inventario.model.Enums.TipoMovimiento;
import com.grupo214.inventario.model.MovimientoStock;
import com.grupo214.inventario.model.OrdenCompra;
import com.grupo214.inventario.model.Producto;
import com.grupo214.inventario.model.StockSucursal;
import com.grupo214.inventario.model.Sucursal;
import com.grupo214.inventario.model.Alerta;
import com.grupo214.inventario.model.Usuario;
import com.grupo214.inventario.repository.StockSucursalRepository;
import com.grupo214.inventario.security.AuthContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Reportes consolidados (RF-13) y datos del panel principal.
 * Regla 3: el stock consolidado de la cadena es una vista calculada, no un valor almacenado.
 */
@Service
public class ReporteService {

    private final StockSucursalRepository stockRepository;
    private final MongoTemplate mongo;
    private final Lookup lookup;
    private final int diasVencimiento;

    public ReporteService(StockSucursalRepository stockRepository, MongoTemplate mongo, Lookup lookup,
                          @Value("${app.alertas.dias-vencimiento}") int diasVencimiento) {
        this.stockRepository = stockRepository;
        this.mongo = mongo;
        this.lookup = lookup;
        this.diasVencimiento = diasVencimiento;
    }

    /** Stock total por producto con el desglose por sucursal. */
    public List<ConsolidadoItem> stockConsolidado() {
        List<StockSucursal> docs = stockRepository.findAll();
        Map<String, Producto> productos = lookup.productos(
                docs.stream().map(d -> d.productoId).collect(Collectors.toList()));
        Map<String, Sucursal> sucursales = lookup.sucursales(
                docs.stream().map(d -> d.sucursalId).collect(Collectors.toList()));
        Map<String, Categoria> categorias = lookup.categorias(
                productos.values().stream().map(p -> p.categoriaId).collect(Collectors.toList()));

        Map<String, List<StockSucursal>> porProducto = new LinkedHashMap<>();
        for (StockSucursal d : docs) {
            porProducto.computeIfAbsent(d.productoId, k -> new ArrayList<>()).add(d);
        }
        List<ConsolidadoItem> resultado = new ArrayList<>();
        for (Map.Entry<String, List<StockSucursal>> e : porProducto.entrySet()) {
            Producto p = productos.get(e.getKey());
            if (p == null) {
                continue;
            }
            int total = 0;
            List<StockPorSucursal> detalle = new ArrayList<>();
            for (StockSucursal d : e.getValue()) {
                total += d.cantidadActual;
                Sucursal s = sucursales.get(d.sucursalId);
                detalle.add(new StockPorSucursal(d.sucursalId, Lookup.nombre(s), d.cantidadActual, d.stockMinimo,
                        d.stockMinimo > 0 && d.cantidadActual <= d.stockMinimo));
            }
            detalle.sort(Comparator.comparing(x -> x.sucursalNombre() == null ? "" : x.sucursalNombre()));
            Categoria c = categorias.get(p.categoriaId);
            resultado.add(new ConsolidadoItem(p.id, p.nombre, c == null ? null : c.nombre, p.unidadMedida, total, detalle));
        }
        resultado.sort(Comparator.comparing(ConsolidadoItem::productoNombre, String.CASE_INSENSITIVE_ORDER));
        return resultado;
    }

    /**
     * Resumen de movimientos entre dos fechas (por defecto, últimos 30 días).
     * Los movimientos anulados y sus ajustes inversos no se cuentan.
     */
    public ResumenMovimientos resumenMovimientos(Usuario actor, LocalDate desde, LocalDate hasta, String sucursalId) {
        LocalDate fin = hasta != null ? hasta : LocalDate.now(Lookup.ZONA);
        LocalDate inicio = desde != null ? desde : fin.minusDays(30);

        Query query = new Query();
        Criteria fecha = Criteria.where("fecha")
                .gte(inicio.atStartOfDay(Lookup.ZONA).toInstant())
                .lt(fin.plusDays(1).atStartOfDay(Lookup.ZONA).toInstant());
        query.addCriteria(fecha);
        if (!AuthContext.esAdmin(actor)) {
            query.addCriteria(Criteria.where("sucursalId").is(actor.sucursalId));
        } else if (sucursalId != null && !sucursalId.isBlank()) {
            query.addCriteria(Criteria.where("sucursalId").is(sucursalId));
        }
        List<MovimientoStock> movimientos = mongo.find(query, MovimientoStock.class);

        Set<String> excluidos = new HashSet<>();
        for (MovimientoStock m : movimientos) {
            if (m.movimientoOrigenId != null) {
                excluidos.add(m.id);
                excluidos.add(m.movimientoOrigenId);
            }
        }

        Map<String, long[]> porSubtipo = new TreeMap<>();
        Map<String, long[]> porSucursal = new LinkedHashMap<>();
        long total = 0;
        long uEntrada = 0;
        long uSalida = 0;
        for (MovimientoStock m : movimientos) {
            if (excluidos.contains(m.id)) {
                continue;
            }
            total++;
            boolean entrada = m.tipo == TipoMovimiento.ENTRADA;
            if (entrada) {
                uEntrada += m.cantidad;
            } else {
                uSalida += m.cantidad;
            }
            long[] st = porSubtipo.computeIfAbsent(m.tipo + "|" + m.subtipo, k -> new long[2]);
            st[0]++;
            st[1] += m.cantidad;
            long[] ss = porSucursal.computeIfAbsent(m.sucursalId, k -> new long[3]);
            ss[entrada ? 0 : 1] += m.cantidad;
            ss[2]++;
        }

        List<ResumenSubtipo> listaSubtipos = new ArrayList<>();
        for (Map.Entry<String, long[]> e : porSubtipo.entrySet()) {
            String[] partes = e.getKey().split("\\|");
            listaSubtipos.add(new ResumenSubtipo(TipoMovimiento.valueOf(partes[0]),
                    SubtipoMovimiento.valueOf(partes[1]), e.getValue()[0], e.getValue()[1]));
        }
        Map<String, Sucursal> sucursales = lookup.sucursales(new ArrayList<>(porSucursal.keySet()));
        List<ResumenSucursal> listaSucursales = new ArrayList<>();
        for (Map.Entry<String, long[]> e : porSucursal.entrySet()) {
            listaSucursales.add(new ResumenSucursal(e.getKey(), Lookup.nombre(sucursales.get(e.getKey())),
                    e.getValue()[0], e.getValue()[1], e.getValue()[2]));
        }
        listaSucursales.sort(Comparator.comparing(x -> x.sucursalNombre() == null ? "" : x.sucursalNombre()));
        return new ResumenMovimientos(inicio, fin, total, uEntrada, uSalida, listaSubtipos, listaSucursales);
    }

    /** Productos perecederos con stock que vencen dentro de N días (o ya vencidos). */
    public List<VencimientoItem> vencimientos(Usuario actor, Integer dias) {
        int ventana = dias != null && dias >= 0 ? dias : diasVencimiento;
        LocalDate hoy = LocalDate.now(Lookup.ZONA);
        List<StockSucursal> docs = stockRepository
                .findByFechaVencimientoLessThanEqualAndCantidadActualGreaterThan(hoy.plusDays(ventana), 0);
        if (!AuthContext.esAdmin(actor)) {
            docs = docs.stream().filter(d -> actor.sucursalId != null && actor.sucursalId.equals(d.sucursalId))
                    .collect(Collectors.toList());
        }
        Map<String, Producto> productos = lookup.productos(
                docs.stream().map(d -> d.productoId).collect(Collectors.toList()));
        Map<String, Sucursal> sucursales = lookup.sucursales(
                docs.stream().map(d -> d.sucursalId).collect(Collectors.toList()));
        List<VencimientoItem> resultado = new ArrayList<>();
        for (StockSucursal d : docs) {
            Producto p = productos.get(d.productoId);
            if (p == null || !p.perecedero) {
                continue;
            }
            long restantes = ChronoUnit.DAYS.between(hoy, d.fechaVencimiento);
            resultado.add(new VencimientoItem(p.id, p.nombre, d.sucursalId, Lookup.nombre(sucursales.get(d.sucursalId)),
                    d.cantidadActual, d.fechaVencimiento, restantes, restantes < 0));
        }
        resultado.sort(Comparator.comparing(VencimientoItem::fechaVencimiento));
        return resultado;
    }

    public DashboardResponse dashboard(Usuario actor) {
        boolean admin = AuthContext.esAdmin(actor);

        long productos = mongo.count(new Query(Criteria.where("activo").is(true)), Producto.class);
        long sucursales = admin ? mongo.count(new Query(Criteria.where("activa").is(true)), Sucursal.class) : 1;

        Query qAlertas = new Query(Criteria.where("resuelta").is(false));
        if (!admin) {
            qAlertas.addCriteria(Criteria.where("sucursalId").is(actor.sucursalId));
            qAlertas.addCriteria(Criteria.where("tipo").ne(TipoAlerta.APROBACION_MONTO));
        }
        long alertas = mongo.count(qAlertas, Alerta.class);

        List<StockSucursal> stocks = admin ? stockRepository.findAll() : stockRepository.findBySucursalId(actor.sucursalId);
        long bajoMinimo = stocks.stream().filter(s -> s.stockMinimo > 0 && s.cantidadActual <= s.stockMinimo).count();

        long proximos = vencimientos(actor, null).size();

        Query qMov = new Query(Criteria.where("fecha").gte(Instant.now().minus(7, ChronoUnit.DAYS)));
        if (!admin) {
            qMov.addCriteria(Criteria.where("sucursalId").is(actor.sucursalId));
        }
        long movimientos = mongo.count(qMov, MovimientoStock.class);

        long pendientes = admin
                ? mongo.count(new Query(Criteria.where("estado").is(EstadoOrden.PENDIENTE)), OrdenCompra.class)
                : 0;
        return new DashboardResponse(productos, sucursales, alertas, bajoMinimo, proximos, movimientos, pendientes);
    }
}
