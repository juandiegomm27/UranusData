package com.uranusdata.inventario.equipos.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.springframework.data.domain.Page;

/**
 * Plana a propósito: inventario busca total y last_page en la raíz, no bajo
 * «pagination» como el resto. Cambiarlo obligaría a tocar Angular.
 */
public record PaginaInventario(
        List<EquipoResponse> data,
        long total,
        @JsonProperty("current_page") int currentPage,
        @JsonProperty("per_page") int perPage,
        @JsonProperty("last_page") int lastPage,
        Integer from,
        Integer to) {

    public static PaginaInventario de(Page<EquipoResponse> pagina) {
        int enEstaPagina = pagina.getNumberOfElements();
        int desplazamiento = (int) pagina.getPageable().getOffset();

        return new PaginaInventario(
                pagina.getContent(),
                pagina.getTotalElements(),
                pagina.getNumber() + 1,
                pagina.getSize(),
                // Con cero resultados, Laravel devuelve 1, no 0: así la
                // paginación del frontend no se queda sin páginas.
                Math.max(pagina.getTotalPages(), 1),
                enEstaPagina == 0 ? null : desplazamiento + 1,
                enEstaPagina == 0 ? null : desplazamiento + enEstaPagina);
    }
}
