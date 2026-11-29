package com.grupo214.inventario.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;

@Document("sucursal")
public class Sucursal {

    @Id
    public String id;
    @Indexed(unique = true)
    public String nombre;
    public String direccion;
    @Field(targetType = FieldType.OBJECT_ID)
    public String responsableId;
    public boolean activa = true;
    public Instant fechaCreacion;
}
