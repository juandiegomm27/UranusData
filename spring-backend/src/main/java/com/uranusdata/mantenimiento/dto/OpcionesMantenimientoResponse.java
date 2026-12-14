package com.uranusdata.mantenimiento.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Catálogos para los selectores del módulo. Va sin envoltorio ApiResponse
 * porque el Angular lee res.tipos_mantenimiento y res.estados_mantenimiento en
 * la raíz, igual que hace inventario con sus opciones.
 */
public record OpcionesMantenimientoResponse(
        @JsonProperty("tipos_mantenimiento") List<Tipo> tiposMantenimiento,
        @JsonProperty("estados_mantenimiento") List<Estado> estadosMantenimiento) {

    public record Tipo(
            @JsonProperty("cod_tipo_mantenimiento") Integer codTipoMantenimiento,
            @JsonProperty("tipo_mantenimiento") String tipoMantenimiento) {
    }

    public record Estado(
            @JsonProperty("cod_estado_mantenimiento") Integer codEstadoMantenimiento,
            String estado) {
    }
}
