package com.grupo214.inventario.service;

import com.grupo214.inventario.dto.Dtos.CategoriaRequest;
import com.grupo214.inventario.exception.ApiException;
import com.grupo214.inventario.model.Categoria;
import com.grupo214.inventario.repository.CategoriaRepository;
import com.grupo214.inventario.repository.ProductoRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;

    public CategoriaService(CategoriaRepository categoriaRepository, ProductoRepository productoRepository) {
        this.categoriaRepository = categoriaRepository;
        this.productoRepository = productoRepository;
    }

    public List<Categoria> listar() {
        return categoriaRepository.findAll(Sort.by("nombre"));
    }

    public Categoria obtener(String id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Categoría no encontrada"));
    }

    public Categoria crear(CategoriaRequest req) {
        String nombre = req.nombre().trim();
        categoriaRepository.findByNombreIgnoreCase(nombre).ifPresent(existente -> {
            throw ApiException.conflict("Ya existe una categoría con ese nombre");
        });
        Categoria c = new Categoria();
        c.fechaCreacion = Instant.now();
        c.nombre = nombre;
        c.atributosEsperados = limpiar(req.atributosEsperados());
        return categoriaRepository.save(c);
    }

    public Categoria actualizar(String id, CategoriaRequest req) {
        Categoria c = obtener(id);
        String nombre = req.nombre().trim();
        categoriaRepository.findByNombreIgnoreCase(nombre).ifPresent(otra -> {
            if (!otra.id.equals(c.id)) {
                throw ApiException.conflict("Ya existe una categoría con ese nombre");
            }
        });
        c.nombre = nombre;
        c.atributosEsperados = limpiar(req.atributosEsperados());
        return categoriaRepository.save(c);
    }

    public void eliminar(String id) {
        Categoria c = obtener(id);
        if (productoRepository.existsByCategoriaId(c.id)) {
            throw ApiException.conflict("No se puede eliminar: hay productos asociados a esta categoría");
        }
        categoriaRepository.delete(c);
    }

    private static List<String> limpiar(List<String> atributos) {
        List<String> res = new ArrayList<>();
        if (atributos != null) {
            for (String a : atributos) {
                if (a != null && !a.isBlank() && !res.contains(a.trim())) {
                    res.add(a.trim());
                }
            }
        }
        return res;
    }
}
