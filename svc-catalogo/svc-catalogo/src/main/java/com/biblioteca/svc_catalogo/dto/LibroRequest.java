package com.biblioteca.svc_catalogo.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class LibroRequest {

    @NotBlank(message = "El isbn es obligatorio")
    private String isbn;

    @NotBlank(message = "El título es obligatorio")
    private String titulo;

    @NotBlank(message = "El autor es obligatorio")
    private String autor;

    private String genero;

    private Integer anioPublicacion;

    @NotNull(message = "Las copias totales son obligatorias")
    @Min(0)
    private Integer copiasTotales;

    // Si no se envía, se asume que todas las copias están disponibles
    @Min(0)
    private Integer copiasDisponibles;
}
