package com.uranusdata.reservas.api;

import java.util.List;

/** Contrato de consulta expuesto por Reservas a otros módulos del monolito. */
public interface ReservaHistorialApi {
    List<MovimientoPrestamo> movimientosPrestamoDelEquipo(Integer idElemento);
}
