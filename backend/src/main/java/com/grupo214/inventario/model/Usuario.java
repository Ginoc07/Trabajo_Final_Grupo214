package com.grupo214.inventario.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.grupo214.inventario.model.Enums.Rol;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;

@Document("usuario")
public class Usuario {

    @Id
    public String id;
    public String nombre;
    @Indexed(unique = true)
    public String email;
    @JsonIgnore
    public String passwordHash;
    public Rol rol;
    @Field(targetType = FieldType.OBJECT_ID)
    public String sucursalId;
    public boolean activo = true;
    public Instant fechaCreacion;
    public Instant ultimoAcceso;
}
