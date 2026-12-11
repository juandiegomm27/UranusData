package com.uranusdata.reservas.dto;

import java.time.LocalDate;
import java.util.List;

public record ActualizarReservaRequest(LocalDate fecha, LocalDate plazo, List<DetalleReservaRequest> detalles) {}
