package com.uranusdata.reservas.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Los nombres con guion bajo son los que envía Angular: cambiarlos aquí
 * obliga a cambiarlos allí.
 */
public final class ReservaRequests {

    private ReservaRequests() {
    }

    /** Una línea de la reserva: o un equipo, o unidades de un accesorio. */
    public record Detalle(Integer id_elemento, Integer id_stock, Integer cantidad) {
    }

    public record Solicitud(LocalDate fecha, LocalDate plazo, List<Detalle> detalles) {
    }

    /** num_estado: 2 aprueba, 3 rechaza. */
    public record Decision(Integer num_estado) {
    }
}
