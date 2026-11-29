package com.grupo214.inventario.model;

/**
 * Agrupa las enumeraciones del dominio (ver UML.md).
 */
public final class Enums {

    private Enums() {
    }

    public enum Rol {
        ADMIN_CENTRAL,
        ENCARGADO_SUCURSAL
    }

    public enum TipoMovimiento {
        ENTRADA,
        SALIDA
    }

    public enum SubtipoMovimiento {
        COMPRA,
        TRANSFERENCIA,
        DEVOLUCION,
        VENTA,
        MERMA,
        VENCIMIENTO,
        AJUSTE
    }

    public enum EstadoOrden {
        PENDIENTE,
        APROBADA,
        RECHAZADA,
        RECIBIDA,
        CANCELADA
    }

    public enum TipoAlerta {
        STOCK_MINIMO,
        VENCIMIENTO_PROXIMO,
        APROBACION_MONTO
    }
}
