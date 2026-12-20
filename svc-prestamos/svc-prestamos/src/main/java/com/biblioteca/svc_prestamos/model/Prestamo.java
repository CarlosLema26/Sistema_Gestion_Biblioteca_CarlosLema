package com.biblioteca.svc_prestamos.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

@Data
@Entity
@Table(name = "prestamos")
public class Prestamo {

    @Id
    private String id;

    // Referencias lógicas al libro y al miembro (no hay comunicación entre servicios)
    private String isbn;

    private String miembroId;

    private String fechaPrestamo;

    private String fechaDevolucionEstimada;

    private String fechaDevolucionReal;

    private String estado;
}
