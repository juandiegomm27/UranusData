package com.uranusdata.mantenimiento.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Una fila de la tabla de mantenimientos. Los nombres en snake_case son los que
 * ya lee el Angular de lista-mantenimiento y detalle-mantenimiento; cambiarlos
 * obligaría a tocar la vista.
 *
 * {@code elemento} y {@code serial} se guardan en la propia tabla mantenimiento
 * cuando se abre el reporte: son una instantánea, así que el histórico sigue
 * diciendo cómo se llamaba el equipo aunque después lo renombren.
 */
public record MantenimientoResponse(
        @JsonProperty("id_mantenimiento") Integer idMantenimiento,
        String fecha,
        @JsonProperty("cod_tipo_mantenimiento") Integer codTipoMantenimiento,
        @JsonProperty("tipo_mantenimiento") String tipoMantenimiento,
        @JsonProperty("cod_estado_mantenimiento") Integer codEstadoMantenimiento,
        @JsonProperty("estado_mantenimiento") String estadoMantenimiento,
        @JsonProperty("id_elemento") Integer idElemento,
        String elemento,
        String serial,
        String descripcion,
        String observaciones,
        String documento,
        String tecnico) {
}
