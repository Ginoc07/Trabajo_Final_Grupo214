package com.grupo214.inventario.dto;

import com.grupo214.inventario.model.Enums.EstadoOrden;
import com.grupo214.inventario.model.Enums.Rol;
import com.grupo214.inventario.model.Enums.SubtipoMovimiento;
import com.grupo214.inventario.model.Enums.TipoAlerta;
import com.grupo214.inventario.model.Enums.TipoMovimiento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Objetos de transferencia (request / response) expuestos por la API REST.
 */
public final class Dtos {

    private Dtos() {
    }

    // ---------- Autenticación y usuarios ----------

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record LoginResponse(String token, UsuarioResponse usuario) {
    }

    public record UsuarioRequest(
            @NotBlank String nombre,
            @NotBlank @Email String email,
            String password,
            @NotNull Rol rol,
            String sucursalId,
            Boolean activo) {
    }

    public record UsuarioResponse(
            String id, String nombre, String email, Rol rol,
            String sucursalId, String sucursalNombre,
            boolean activo, Instant fechaCreacion, Instant ultimoAcceso) {
    }

    // ---------- Catálogo ----------

    public record CategoriaRequest(@NotBlank String nombre, List<String> atributosEsperados) {
    }

    public record ProductoRequest(
            @NotBlank String nombre,
            String descripcion,
            @NotBlank String categoriaId,
            @NotBlank String unidadMedida,
            @NotNull @DecimalMin("0.0") BigDecimal precio,
            boolean perecedero,
            Map<String, Object> atributosVariables) {
    }

    public record ProductoResponse(
            String id, String nombre, String descripcion,
            String categoriaId, String categoriaNombre,
            String unidadMedida, BigDecimal precio, boolean perecedero,
            Map<String, Object> atributosVariables, boolean activo,
            Instant fechaCreacion, Instant fechaActualizacion) {
    }

    public record SucursalRequest(@NotBlank String nombre, @NotBlank String direccion, String responsableId) {
    }

    public record SucursalResponse(
            String id, String nombre, String direccion,
            String responsableId, String responsableNombre,
            boolean activa, Instant fechaCreacion) {
    }

    public record ProveedorRequest(
            @NotBlank String nombre,
            @NotBlank String cuit,
            String contacto,
            @Email String email,
            String telefono,
            Boolean activo) {
    }

    // ---------- Stock y movimientos ----------

    public record StockResponse(
            String id, String productoId, String productoNombre, String categoriaNombre,
            String unidadMedida, boolean perecedero,
            String sucursalId, String sucursalNombre,
            int cantidadActual, int stockMinimo, boolean bajoMinimo,
            LocalDate fechaVencimiento, Instant fechaActualizacion) {
    }

    public record StockMinimoRequest(
            @NotBlank String productoId,
            @NotBlank String sucursalId,
            @NotNull @Min(0) Integer stockMinimo) {
    }

    public record MovimientoRequest(
            @NotBlank String productoId,
            String sucursalId,
            @NotNull TipoMovimiento tipo,
            @NotNull SubtipoMovimiento subtipo,
            @NotNull @Min(1) Integer cantidad,
            String motivo,
            LocalDate fechaVencimiento) {
    }

    public record TransferenciaRequest(
            @NotBlank String productoId,
            @NotBlank String sucursalOrigenId,
            @NotBlank String sucursalDestinoId,
            @NotNull @Min(1) Integer cantidad,
            String motivo,
            LocalDate fechaVencimiento) {
    }

    public record AnulacionRequest(String motivo) {
    }

    public record MovimientoResponse(
            String id, String productoId, String productoNombre,
            String sucursalId, String sucursalNombre,
            String usuarioId, String usuarioNombre,
            TipoMovimiento tipo, SubtipoMovimiento subtipo,
            int cantidad, String motivo, String movimientoOrigenId,
            boolean anulado, Instant fecha) {
    }

    // ---------- Órdenes de compra ----------

    public record ItemOrdenRequest(
            @NotBlank String productoId,
            @NotNull @Min(1) Integer cantidad,
            @NotNull @DecimalMin("0.0") BigDecimal precioUnitario) {
    }

    public record OrdenCompraRequest(
            @NotBlank String proveedorId,
            @NotBlank String sucursalDestinoId,
            @NotEmpty @Valid List<ItemOrdenRequest> items,
            String observaciones) {
    }

    public record ItemOrdenResponse(
            String id, String productoId, String productoNombre,
            int cantidad, BigDecimal precioUnitario, BigDecimal subtotal) {
    }

    public record OrdenCompraResponse(
            String id, String proveedorId, String proveedorNombre,
            String sucursalDestinoId, String sucursalDestinoNombre,
            String solicitanteId, String solicitanteNombre,
            Instant fecha, EstadoOrden estado, BigDecimal montoTotal,
            boolean requiereAprobacion, String aprobadaPorId, String aprobadaPorNombre,
            Instant fechaAprobacion, String observaciones, List<ItemOrdenResponse> items) {
    }

    /** Fechas de vencimiento por productoId, necesarias al recibir productos perecederos. */
    public record RecepcionRequest(Map<String, LocalDate> vencimientos) {
    }

    // ---------- Alertas ----------

    public record AlertaResponse(
            String id, TipoAlerta tipo,
            String productoId, String productoNombre,
            String sucursalId, String sucursalNombre,
            String ordenCompraId, String mensaje,
            Instant fechaGeneracion, boolean notificada, Instant fechaNotificacion, boolean resuelta) {
    }

    // ---------- Reportes y dashboard ----------

    public record StockPorSucursal(
            String sucursalId, String sucursalNombre,
            int cantidadActual, int stockMinimo, boolean bajoMinimo) {
    }

    public record ConsolidadoItem(
            String productoId, String productoNombre, String categoriaNombre, String unidadMedida,
            int totalCantidad, List<StockPorSucursal> sucursales) {
    }

    public record ResumenSubtipo(TipoMovimiento tipo, SubtipoMovimiento subtipo, long movimientos, long unidades) {
    }

    public record ResumenSucursal(
            String sucursalId, String sucursalNombre,
            long entradas, long salidas, long movimientos) {
    }

    public record ResumenMovimientos(
            LocalDate desde, LocalDate hasta,
            long cantidadMovimientos, long unidadesEntrada, long unidadesSalida,
            List<ResumenSubtipo> porSubtipo, List<ResumenSucursal> porSucursal) {
    }

    public record VencimientoItem(
            String productoId, String productoNombre,
            String sucursalId, String sucursalNombre,
            int cantidadActual, LocalDate fechaVencimiento,
            long diasRestantes, boolean vencido) {
    }

    public record DashboardResponse(
            long totalProductos, long totalSucursales,
            long alertasActivas, long productosBajoMinimo,
            long proximosAVencer, long movimientosUltimos7Dias,
            long ordenesPendientesAprobacion) {
    }
}
