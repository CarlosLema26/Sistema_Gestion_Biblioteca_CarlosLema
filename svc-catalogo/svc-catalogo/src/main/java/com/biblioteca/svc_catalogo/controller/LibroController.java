package com.biblioteca.svc_catalogo.controller;

import com.biblioteca.svc_catalogo.dto.LibroRequest;
import com.biblioteca.svc_catalogo.service.LibroService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class LibroController {

    @Autowired
    private LibroService libroService;

    @PostMapping("/libros")
    public Map<String, Object> create(@Valid @RequestBody LibroRequest request) {
        return libroService.createLibro(request);
    }

    @GetMapping("/libros/{isbn}")
    public Map<String, Object> getByIsbn(@PathVariable String isbn) {
        return libroService.getLibro(isbn);
    }

    @GetMapping("/catalogo/health")
    public Map<String, String> health() {
        return Map.of("service", "svc-catalogo", "status", "UP");
    }
}
