package com.uranusdata.inventario.equipos.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Los cuatro catálogos juntos a propósito: la pantalla los necesita todos
 * antes de pintar la tabla, y cuatro llamadas serían cuatro viajes.
 */
public record OpcionesResponse(
        List<Tipo> tipos,
        List<Marca> marcas,
        List<Estado> estados,
        List<Ubicacion> ubicaciones,
        @JsonProperty("tipos_mantenimiento") List<java.util.Map<String,Object>> tiposMantenimiento) {

    public record Tipo(@JsonProperty("cod_tipo_elemento") Integer cod, String tipo) {
    }

    public record Marca(@JsonProperty("cod_marca") Integer cod, String marca) {
    }

    public record Estado(@JsonProperty("cod_estado_elemento") Integer cod, String estado) {
    }

    public record Ubicacion(@JsonProperty("cod_ubi_elemento") Integer cod, String ubicacion) {
    }
}
