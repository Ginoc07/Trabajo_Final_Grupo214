package com.grupo214.inventario.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document("categoria")
public class Categoria {

    @Id
    public String id;
    @Indexed(unique = true)
    public String nombre;
    /** Nombres de los atributos que deben existir en producto.atributosVariables. */
    public List<String> atributosEsperados = new ArrayList<>();
    public Instant fechaCreacion;
}
