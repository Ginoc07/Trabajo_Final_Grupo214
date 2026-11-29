package com.grupo214.inventario.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.TextIndexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Document("producto")
public class Producto {

    @Id
    public String id;
    @TextIndexed
    public String nombre;
    public String descripcion;
    @Indexed
    @Field(targetType = FieldType.OBJECT_ID)
    public String categoriaId;
    public String unidadMedida;
    @Field(targetType = FieldType.DECIMAL128)
    public BigDecimal precio;
    public boolean perecedero;
    public Map<String, Object> atributosVariables = new LinkedHashMap<>();
    @Indexed
    public boolean activo = true;
    public Instant fechaCreacion;
    public Instant fechaActualizacion;
}
