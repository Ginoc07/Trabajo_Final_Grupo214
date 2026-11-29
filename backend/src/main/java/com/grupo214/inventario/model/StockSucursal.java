package com.grupo214.inventario.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;
import java.time.LocalDate;

@Document("stock_sucursal")
@CompoundIndexes({
        @CompoundIndex(name = "producto_sucursal_unico", def = "{'productoId': 1, 'sucursalId': 1}", unique = true),
        @CompoundIndex(name = "sucursal_cantidad", def = "{'sucursalId': 1, 'cantidadActual': 1}")
})
public class StockSucursal {

    @Id
    public String id;
    @Field(targetType = FieldType.OBJECT_ID)
    public String productoId;
    @Field(targetType = FieldType.OBJECT_ID)
    public String sucursalId;
    public int cantidadActual;
    public int stockMinimo;
    @Indexed
    public LocalDate fechaVencimiento;
    public Instant fechaActualizacion;
}
