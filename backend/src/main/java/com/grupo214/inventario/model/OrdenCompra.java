package com.grupo214.inventario.model;

import com.grupo214.inventario.model.Enums.EstadoOrden;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;

@Document("orden_compra")
public class OrdenCompra {

    @Id
    public String id;
    @Indexed
    @Field(targetType = FieldType.OBJECT_ID)
    public String proveedorId;
    @Field(targetType = FieldType.OBJECT_ID)
    public String solicitanteId;
    /** Sucursal que recibirá la mercadería (ver UML: sucursalDestino). */
    @Field(targetType = FieldType.OBJECT_ID)
    public String sucursalDestinoId;
    public Instant fecha;
    @Indexed
    public EstadoOrden estado;
    @Field(targetType = FieldType.DECIMAL128)
    public BigDecimal montoTotal;
    public boolean requiereAprobacion;
    @Field(targetType = FieldType.OBJECT_ID)
    public String aprobadaPorId;
    public Instant fechaAprobacion;
    public String observaciones;
}
