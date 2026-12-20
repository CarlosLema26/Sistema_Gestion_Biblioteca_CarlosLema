package com.biblioteca.svc_prestamos.service;

import com.biblioteca.svc_prestamos.dto.PrestamoRequest;
import com.biblioteca.svc_prestamos.model.Prestamo;
import com.biblioteca.svc_prestamos.repository.PrestamoRepository;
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
public class PrestamoService {

    private static final String PRESTAMO_KEY_PREFIX = "prestamo:";
    private static final long TTL_SECONDS = 60;
    private static final int DIAS_PRESTAMO = 14;
    // Formato del enunciado: "Fri Jun 05 2026"
    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("EEE MMM dd yyyy", Locale.US);
    private static final ZoneId ZONA = ZoneId.of("America/Guayaquil");

    @Autowired
    private PrestamoRepository prestamoRepository;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private ObjectMapper objectMapper;

    public Map<String, Object> createPrestamo(PrestamoRequest request) {
        LocalDate hoy = LocalDate.now(ZONA);

        Prestamo prestamo = new Prestamo();
        prestamo.setId("PRE-" + System.currentTimeMillis());
        prestamo.setIsbn(request.getIsbn());
        prestamo.setMiembroId(request.getMiembroId());
        prestamo.setFechaPrestamo(hoy.format(FECHA));
        prestamo.setFechaDevolucionEstimada(hoy.plusDays(DIAS_PRESTAMO).format(FECHA));
        prestamo.setEstado("ACTIVO");
        prestamoRepository.save(prestamo);

        return Map.of("mensaje", "Préstamo registrado exitosamente", "id", prestamo.getId());
    }

    /** Busca un préstamo: primero en Redis (cache-aside), si no está, en PostgreSQL. */
    public Map<String, Object> getPrestamo(String id) {
        String cacheKey = PRESTAMO_KEY_PREFIX + id;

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

        Optional<Prestamo> optional = prestamoRepository.findById(id);
        if (optional.isEmpty()) {
            return Map.of("error", "Préstamo no encontrado: " + id);
        }
        Prestamo prestamo = optional.get();

        // Un préstamo activo con la fecha límite vencida pasa a ATRASADO
        if ("ACTIVO".equals(prestamo.getEstado())
                && LocalDate.parse(prestamo.getFechaDevolucionEstimada(), FECHA).isBefore(LocalDate.now(ZONA))) {
            prestamo.setEstado("ATRASADO");
            prestamoRepository.save(prestamo);
        }

        try {
            redis.opsForValue().set(cacheKey, objectMapper.writeValueAsString(prestamo),
                    TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception ignored) {
            // Si Redis falla igual se responde desde PostgreSQL
        }

        return Map.of("fuente", "BASE DE DATOS (~80ms)", "datos", prestamo);
    }

    public Map<String, Object> devolver(String id) {
        Optional<Prestamo> optional = prestamoRepository.findById(id);
        if (optional.isEmpty()) {
            return Map.of("error", "Préstamo no encontrado: " + id);
        }
        Prestamo prestamo = optional.get();
        if ("DEVUELTO".equals(prestamo.getEstado())) {
            return Map.of("error", "El préstamo ya fue devuelto: " + id);
        }
        prestamo.setEstado("DEVUELTO");
        prestamo.setFechaDevolucionReal(LocalDate.now(ZONA).format(FECHA));
        prestamoRepository.save(prestamo);

        // La copia cacheada quedó desactualizada
        redis.delete(PRESTAMO_KEY_PREFIX + id);

        return Map.of("mensaje", "Préstamo devuelto exitosamente", "datos", prestamo);
    }
}
