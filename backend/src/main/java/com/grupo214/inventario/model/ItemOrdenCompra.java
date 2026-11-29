package com.grupo214.inventario.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;

@Document("item_orden_compra")
public class ItemOrdenCompra {

    @Id
    public String id;
    @Indexed
    @Field(targetType = FieldType.OBJECT_ID)
    public String ordenCompraId;
    @Field(targetType = FieldType.OBJECT_ID)
    public String productoId;
    public int cantidad;
    @Field(targetType = FieldType.DECIMAL128)
    public BigDecimal precioUnitario;
    @Field(targetType = FieldType.DECIMAL128)
    public BigDecimal subtotal;
}
