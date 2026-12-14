package com.uranusdata.mantenimiento.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cierre o avance de un reporte. El estado destino solo puede ser 2 (En
 * proceso), 3 (Finalizado) o 4 (Dado de baja); volver a 1 (Pendiente) no es una
 * acción de la vista y borraría el rastro de que alguien ya lo atendió.
 */
public record CompletarMantenimientoRequest(
        @NotBlank(message = "Las observaciones son obligatorias.")
        @Size(max = 2000, message = "Las observaciones no pueden pasar de 2000 caracteres.")
        String observaciones,

        @NotNull(message = "Falta el estado al que se mueve el mantenimiento.")
        @JsonProperty("cod_estado_mantenimiento") Integer codEstadoMantenimiento) {
}
