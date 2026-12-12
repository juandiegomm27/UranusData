package com.uranusdata.reservas.api;

import java.time.OffsetDateTime;

/** Movimiento de préstamo que el módulo de inventario puede añadir a su historial. */
public record MovimientoPrestamo(
        Integer idMovimiento,
        String tipo,
        String descripcion,
        String documento,
        String usuario,
        OffsetDateTime fecha) {}
