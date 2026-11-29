package com.grupo214.inventario.model;

import com.grupo214.inventario.model.Enums.SubtipoMovimiento;
import com.grupo214.inventario.model.Enums.TipoMovimiento;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;

/**
 * Registro histórico inmutable (append-only). Nunca se modifica ni se elimina:
 * para anular un movimiento se genera un ajuste inverso (movimientoOrigenId).
 */
@Document("movimiento_stock")
@CompoundIndexes({
        @CompoundIndex(name = "sucursal_fecha", def = "{'sucursalId': 1, 'fecha': -1}"),
        @CompoundIndex(name = "producto_fecha", def = "{'productoId': 1, 'fecha': -1}")
})
public class MovimientoStock {

    @Id
    public String id;
    @Field(targetType = FieldType.OBJECT_ID)
    public String productoId;
    @Field(targetType = FieldType.OBJECT_ID)
    public String sucursalId;
    @Indexed
    @Field(targetType = FieldType.OBJECT_ID)
    public String usuarioId;
    public TipoMovimiento tipo;
    public SubtipoMovimiento subtipo;
    public int cantidad;
    public String motivo;
    @Field(targetType = FieldType.OBJECT_ID)
    public String movimientoOrigenId;
    public Instant fecha;
}
