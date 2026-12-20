package com.biblioteca.svc_catalogo.service;

import com.biblioteca.svc_catalogo.dto.LibroRequest;
import com.biblioteca.svc_catalogo.model.Libro;
import com.biblioteca.svc_catalogo.repository.LibroRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Service
public class LibroService {

    private static final String LIBRO_KEY_PREFIX = "libro:";
    private static final long TTL_SECONDS = 60;

    @Autowired
    private LibroRepository libroRepository;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private ObjectMapper objectMapper;

    public Map<String, Object> createLibro(LibroRequest request) {
        if (libroRepository.existsById(request.getIsbn())) {
            return Map.of("error", "El libro ya existe: " + request.getIsbn());
        }
        int disponibles = request.getCopiasDisponibles() != null
                ? request.getCopiasDisponibles()
                : request.getCopiasTotales();
        if (disponibles > request.getCopiasTotales()) {
            return Map.of("error", "Las copias disponibles no pueden superar las copias totales");
        }

        Libro libro = new Libro();
        libro.setIsbn(request.getIsbn());
        libro.setTitulo(request.getTitulo());
        libro.setAutor(request.getAutor());
        libro.setGenero(request.getGenero());
        libro.setAnioPublicacion(request.getAnioPublicacion());
        libro.setCopiasTotales(request.getCopiasTotales());
        libro.setCopiasDisponibles(disponibles);
        libro.setDisponible(disponibles > 0);
        libroRepository.save(libro);

        redis.delete(LIBRO_KEY_PREFIX + libro.getIsbn());

        return Map.of("mensaje", "Libro creado exitosamente", "isbn", libro.getIsbn());
    }

    /** Busca un libro: primero en Redis (cache-aside), si no está, en PostgreSQL. */
    public Map<String, Object> getLibro(String isbn) {
        String cacheKey = LIBRO_KEY_PREFIX + isbn;

        String cached = redis.opsForValue().get(cacheKey);
        if (cached != null) {
            try {
                Map<String, Object> fromCache =
                        objectMapper.readValue(cached, new TypeReference<Map<String, Object>>() {});
                return Map.of("fuente", "CACHE Redis (~2ms)", "datos", fromCache);
            } catch (Exception e) {
                redis.delete(cacheKey);
            }
        }

        Optional<Libro> optional = libroRepository.findById(isbn);
        if (optional.isEmpty()) {
            return Map.of("error", "Libro no encontrado: " + isbn);
        }
        Libro libro = optional.get();

        try {
            redis.opsForValue().set(cacheKey, objectMapper.writeValueAsString(libro),
                    TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception ignored) {
            // Si Redis falla igual se responde desde PostgreSQL
        }

        return Map.of("fuente", "BASE DE DATOS (~80ms)", "datos", libro);
    }
}
