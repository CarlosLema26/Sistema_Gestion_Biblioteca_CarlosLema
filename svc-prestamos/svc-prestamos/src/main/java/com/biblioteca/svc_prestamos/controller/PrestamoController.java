package com.biblioteca.svc_prestamos.controller;

import com.biblioteca.svc_prestamos.dto.PrestamoRequest;
import com.biblioteca.svc_prestamos.service.PrestamoService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class PrestamoController {

    @Autowired
    private PrestamoService prestamoService;

    @PostMapping({"", "/"})
    public Map<String, Object> create(@Valid @RequestBody PrestamoRequest request) {
        return prestamoService.createPrestamo(request);
    }

    @GetMapping("/{id}")
    public Map<String, Object> getById(@PathVariable String id) {
        return prestamoService.getPrestamo(id);
    }

    @PutMapping("/{id}/devolver")
    public Map<String, Object> devolver(@PathVariable String id) {
        return prestamoService.devolver(id);
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("service", "svc-prestamos", "status", "UP");
    }
}
