package com.biblioteca.svc_miembros.service;

import com.biblioteca.svc_miembros.dto.MiembroRequest;
import com.biblioteca.svc_miembros.model.Miembro;
import com.biblioteca.svc_miembros.repository.MiembroRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Service
public class MiembroService {

    private static final String MIEMBRO_KEY_PREFIX = "miembro:";
    private static final long TTL_SECONDS = 120;
    // Formato del enunciado: "Mon Jan 12 2026"
    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("EEE MMM dd yyyy", Locale.US);

    @Autowired
    private MiembroRepository miembroRepository;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private ObjectMapper objectMapper;

    public Map<String, Object> createMiembro(MiembroRequest request) {
        Miembro miembro = new Miembro();
        // M001, M002, ... (no hay endpoint para borrar miembros, así que no se repiten)
        miembro.setId(String.format("M%03d", miembroRepository.count() + 1));
        miembro.setNombre(request.getNombre());
        miembro.setEmail(request.getEmail());
        miembro.setTipoMiembro(request.getTipoMiembro());
        miembro.setFechaRegistro(LocalDate.now(ZoneId.of("America/Guayaquil")).format(FECHA));
        miembro.setPrestamosActivos(0);
        miembroRepository.save(miembro);

        redis.delete(MIEMBRO_KEY_PREFIX + miembro.getId());

        return Map.of("mensaje", "Miembro registrado exitosamente", "id", miembro.getId());
    }

    /** Busca un miembro: primero en Redis (cache-aside), si no está, en PostgreSQL. */
    public Map<String, Object> getMiembro(String id) {
        String cacheKey = MIEMBRO_KEY_PREFIX + id;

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

        Optional<Miembro> optional = miembroRepository.findById(id);
        if (optional.isEmpty()) {
            return Map.of("error", "Miembro no encontrado: " + id);
        }
        Miembro miembro = optional.get();

        try {
            redis.opsForValue().set(cacheKey, objectMapper.writeValueAsString(miembro),
                    TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception ignored) {
            // Si Redis falla igual se responde desde PostgreSQL
        }

        return Map.of("fuente", "BASE DE DATOS (~80ms)", "datos", miembro);
    }
}
