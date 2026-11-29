package com.grupo214.inventario.config;

import com.grupo214.inventario.dto.Dtos.ItemOrdenRequest;
import com.grupo214.inventario.dto.Dtos.OrdenCompraRequest;
import com.grupo214.inventario.dto.Dtos.StockMinimoRequest;
import com.grupo214.inventario.model.Categoria;
import com.grupo214.inventario.model.Enums.Rol;
import com.grupo214.inventario.model.Enums.SubtipoMovimiento;
import com.grupo214.inventario.model.Enums.TipoMovimiento;
import com.grupo214.inventario.model.Producto;
import com.grupo214.inventario.model.Proveedor;
import com.grupo214.inventario.model.Sucursal;
import com.grupo214.inventario.model.Usuario;
import com.grupo214.inventario.repository.CategoriaRepository;
import com.grupo214.inventario.repository.ProductoRepository;
import com.grupo214.inventario.repository.ProveedorRepository;
import com.grupo214.inventario.repository.SucursalRepository;
import com.grupo214.inventario.repository.UsuarioRepository;
import com.grupo214.inventario.service.AlertaService;
import com.grupo214.inventario.service.Lookup;
import com.grupo214.inventario.service.MovimientoService;
import com.grupo214.inventario.service.OrdenCompraService;
import com.grupo214.inventario.service.StockService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Carga inicial: crea el administrador central y, opcionalmente, datos de demostración
 * (3 sucursales, usuarios, catálogo, stock y alertas). Solo corre si no hay usuarios.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final String PASSWORD_ENCARGADOS = "Encargado1234!";

    private final UsuarioRepository usuarioRepository;
    private final SucursalRepository sucursalRepository;
    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;
    private final ProveedorRepository proveedorRepository;
    private final PasswordEncoder passwordEncoder;
    private final MovimientoService movimientoService;
    private final StockService stockService;
    private final AlertaService alertaService;
    private final OrdenCompraService ordenCompraService;

    @Value("${app.seed.enabled}")
    private boolean enabled;
    @Value("${app.seed.demo-data}")
    private boolean demoData;
    @Value("${app.seed.admin-email}")
    private String adminEmail;
    @Value("${app.seed.admin-password}")
    private String adminPassword;

    public DataSeeder(UsuarioRepository usuarioRepository, SucursalRepository sucursalRepository,
                      CategoriaRepository categoriaRepository, ProductoRepository productoRepository,
                      ProveedorRepository proveedorRepository, PasswordEncoder passwordEncoder,
                      MovimientoService movimientoService, StockService stockService,
                      AlertaService alertaService, OrdenCompraService ordenCompraService) {
        this.usuarioRepository = usuarioRepository;
        this.sucursalRepository = sucursalRepository;
        this.categoriaRepository = categoriaRepository;
        this.productoRepository = productoRepository;
        this.proveedorRepository = proveedorRepository;
        this.passwordEncoder = passwordEncoder;
        this.movimientoService = movimientoService;
        this.stockService = stockService;
        this.alertaService = alertaService;
        this.ordenCompraService = ordenCompraService;
    }

    @Override
    public void run(String... args) {
        if (!enabled || usuarioRepository.count() > 0) {
            return;
        }
        log.info("Base de datos vacía: cargando datos iniciales...");
        Usuario admin = crearUsuario("Administrador Central", adminEmail, adminPassword, Rol.ADMIN_CENTRAL, null);
        if (!demoData) {
            log.info("Datos iniciales cargados (solo administrador: {})", adminEmail);
            return;
        }

        // Sucursales y encargados
        Sucursal centro = crearSucursal("Sucursal Centro", "Av. San Martín 1200");
        Sucursal norte = crearSucursal("Sucursal Norte", "Av. Rivadavia 4500");
        Sucursal sur = crearSucursal("Sucursal Sur", "Calle Belgrano 850");
        Usuario e1 = crearUsuario("Laura Pérez", "encargado.centro@inventario.com", PASSWORD_ENCARGADOS,
                Rol.ENCARGADO_SUCURSAL, centro.id);
        Usuario e2 = crearUsuario("Martín Gómez", "encargado.norte@inventario.com", PASSWORD_ENCARGADOS,
                Rol.ENCARGADO_SUCURSAL, norte.id);
        Usuario e3 = crearUsuario("Sofía Díaz", "encargado.sur@inventario.com", PASSWORD_ENCARGADOS,
                Rol.ENCARGADO_SUCURSAL, sur.id);
        centro.responsableId = e1.id;
        norte.responsableId = e2.id;
        sur.responsableId = e3.id;
        sucursalRepository.saveAll(List.of(centro, norte, sur));

        // Categorías y productos
        Categoria lacteos = crearCategoria("Lácteos", "marca");
        Categoria bebidas = crearCategoria("Bebidas", "marca");
        Categoria almacen = crearCategoria("Almacén", "marca");
        Categoria limpieza = crearCategoria("Limpieza", "marca");
        Categoria electronica = crearCategoria("Electrónica", "garantiaMeses");

        Producto leche = crearProducto("Leche entera 1L", lacteos, "unidad", "1200", true, "marca", "Campo Verde");
        Producto yogur = crearProducto("Yogur firme 190g", lacteos, "unidad", "650", true, "marca", "Campo Verde");
        Producto queso = crearProducto("Queso cremoso", lacteos, "kg", "9800", true, "marca", "La Pradera");
        Producto gaseosa = crearProducto("Gaseosa cola 2.25L", bebidas, "unidad", "2100", false, "marca", "Cola Sur");
        Producto agua = crearProducto("Agua mineral 2L", bebidas, "unidad", "900", false, "marca", "Manantial");
        Producto arroz = crearProducto("Arroz largo fino 1kg", almacen, "unidad", "1500", false, "marca", "Don Julio");
        Producto fideos = crearProducto("Fideos spaghetti 500g", almacen, "unidad", "1100", false, "marca", "Nonna");
        Producto aceite = crearProducto("Aceite de girasol 900ml", almacen, "unidad", "2800", false, "marca", "Sol de Mayo");
        Producto lavandina = crearProducto("Lavandina 1L", limpieza, "unidad", "850", false, "marca", "Brillo");
        Producto detergente = crearProducto("Detergente 750ml", limpieza, "unidad", "1300", false, "marca", "Brillo");
        Producto pilas = crearProducto("Pilas AA x4", electronica, "pack", "2600", false, "garantiaMeses", "6");
        Producto lampara = crearProducto("Lámpara LED 9W", electronica, "unidad", "1800", false, "garantiaMeses", "12");

        crearProveedor("Distribuidora Lácteos del Sur S.A.", "30-71234567-1", "Carlos Ruiz",
                "ventas@lacteosdelsur.example", "351-4000001");
        Proveedor mayorista = crearProveedor("Mayorista Alimentos S.R.L.", "30-70987654-3", "Ana Torres",
                "pedidos@mayoristaalimentos.example", "351-4000002");
        crearProveedor("Limpieza y Electro S.A.", "30-71111222-9", "Pablo Sosa",
                "contacto@limpiezayelectro.example", "351-4000003");

        // Stock inicial (mediante movimientos, respetando la regla 9) y mínimos
        LocalDate hoy = LocalDate.now(Lookup.ZONA);
        Map<Sucursal, int[]> cantidadesBase = new LinkedHashMap<>();
        cantidadesBase.put(centro, new int[]{20, 30, 15, 60, 80, 70, 50, 25, 40, 35, 45, 30});
        cantidadesBase.put(norte, new int[]{25, 24, 10, 48, 60, 55, 40, 20, 30, 28, 36, 24});
        cantidadesBase.put(sur, new int[]{18, 22, 8, 36, 50, 45, 30, 18, 25, 20, 30, 20});
        List<Producto> productos = List.of(leche, yogur, queso, gaseosa, agua, arroz, fideos, aceite,
                lavandina, detergente, pilas, lampara);
        int[] diasVencimientoCentro = {25, 30, 20};
        int[] diasVencimientoNorte = {4, 18, 3};     // próximos a vencer: generan alertas
        int[] diasVencimientoSur = {12, 40, 22};
        for (Map.Entry<Sucursal, int[]> entry : cantidadesBase.entrySet()) {
            Sucursal s = entry.getKey();
            int[] dias = s == centro ? diasVencimientoCentro : s == norte ? diasVencimientoNorte : diasVencimientoSur;
            for (int i = 0; i < productos.size(); i++) {
                Producto p = productos.get(i);
                LocalDate vencimiento = p.perecedero ? hoy.plusDays(dias[i]) : null;
                movimientoService.ejecutar(admin, p.id, s.id, TipoMovimiento.ENTRADA, SubtipoMovimiento.COMPRA,
                        entry.getValue()[i], "Stock inicial", vencimiento, null);
                int minimo = p.perecedero ? 12 : 15;
                stockService.configurarMinimo(new StockMinimoRequest(p.id, s.id, minimo));
            }
        }

        // Ventas y mermas de ejemplo (la salida de yogur en Centro deja el stock bajo el mínimo)
        movimientoService.ejecutar(e1, yogur.id, centro.id, TipoMovimiento.SALIDA, SubtipoMovimiento.VENTA,
                20, "Ventas del día", null, null);
        movimientoService.ejecutar(e1, gaseosa.id, centro.id, TipoMovimiento.SALIDA, SubtipoMovimiento.VENTA,
                12, "Ventas del día", null, null);
        movimientoService.ejecutar(e2, arroz.id, norte.id, TipoMovimiento.SALIDA, SubtipoMovimiento.VENTA,
                15, "Ventas del día", null, null);
        movimientoService.ejecutar(e3, lavandina.id, sur.id, TipoMovimiento.SALIDA, SubtipoMovimiento.MERMA,
                2, "Envases rotos", null, null);

        // Órdenes de compra: una pendiente de aprobación (supera el umbral) y una aprobada automáticamente
        ordenCompraService.crear(admin, new OrdenCompraRequest(mayorista.id, centro.id, List.of(
                new ItemOrdenRequest(arroz.id, 400, new BigDecimal("1100")),
                new ItemOrdenRequest(fideos.id, 300, new BigDecimal("800"))), "Reposición mensual"));
        ordenCompraService.crear(admin, new OrdenCompraRequest(mayorista.id, norte.id, List.of(
                new ItemOrdenRequest(aceite.id, 40, new BigDecimal("2000"))), "Pedido urgente"));

        alertaService.generarAlertasVencimiento();
        log.info("Datos de demostración cargados. Admin: {} | Encargados: contraseña de ejemplo \"{}\"",
                adminEmail, PASSWORD_ENCARGADOS);
    }

    private Usuario crearUsuario(String nombre, String email, String password, Rol rol, String sucursalId) {
        Usuario u = new Usuario();
        u.nombre = nombre;
        u.email = email.trim().toLowerCase();
        u.passwordHash = passwordEncoder.encode(password);
        u.rol = rol;
        u.sucursalId = sucursalId;
        u.activo = true;
        u.fechaCreacion = Instant.now();
        return usuarioRepository.save(u);
    }

    private Sucursal crearSucursal(String nombre, String direccion) {
        Sucursal s = new Sucursal();
        s.nombre = nombre;
        s.direccion = direccion;
        s.activa = true;
        s.fechaCreacion = Instant.now();
        return sucursalRepository.save(s);
    }

    private Categoria crearCategoria(String nombre, String... atributos) {
        Categoria c = new Categoria();
        c.nombre = nombre;
        c.atributosEsperados = List.of(atributos);
        c.fechaCreacion = Instant.now();
        return categoriaRepository.save(c);
    }

    private Producto crearProducto(String nombre, Categoria categoria, String unidad, String precio,
                                   boolean perecedero, String atributo, String valorAtributo) {
        Producto p = new Producto();
        p.nombre = nombre;
        p.categoriaId = categoria.id;
        p.unidadMedida = unidad;
        p.precio = new BigDecimal(precio);
        p.perecedero = perecedero;
        p.atributosVariables = new LinkedHashMap<>();
        p.atributosVariables.put(atributo, "garantiaMeses".equals(atributo) ? (Object) Integer.valueOf(valorAtributo) : valorAtributo);
        p.activo = true;
        p.fechaCreacion = Instant.now();
        p.fechaActualizacion = p.fechaCreacion;
        return productoRepository.save(p);
    }

    private Proveedor crearProveedor(String nombre, String cuit, String contacto, String email, String telefono) {
        Proveedor p = new Proveedor();
        p.nombre = nombre;
        p.cuit = cuit;
        p.contacto = contacto;
        p.email = email;
        p.telefono = telefono;
        p.activo = true;
        return proveedorRepository.save(p);
    }
}
