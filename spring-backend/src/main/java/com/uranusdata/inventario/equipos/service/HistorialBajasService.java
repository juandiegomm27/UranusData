package com.uranusdata.inventario.equipos.service;

import com.uranusdata.inventario.equipos.repository.HistorialBajasRepository;
import com.uranusdata.shared.web.ApiException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta y restauración del historial de bajas. */
@Service
public class HistorialBajasService {

    private static final int POR_PAGINA = 15;
    private static final String TIPO_ACTIVO = "activo";
    private static final String TIPO_ACCESORIO = "accesorio";

    private final HistorialBajasRepository repositorio;

    public HistorialBajasService(HistorialBajasRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> historial(String tipo, Integer page) {
        int pagina = (page == null || page < 1) ? 1 : page;
        String filtro = (TIPO_ACTIVO.equals(tipo) || TIPO_ACCESORIO.equals(tipo)) ? tipo : null;

        long total = repositorio.contar(filtro);
        long unidades = repositorio.sumarUnidades(filtro);
        List<Map<String, Object>> filas = repositorio.listar(filtro, POR_PAGINA, (pagina - 1) * POR_PAGINA);

        return Map.of(
                "success", true,
                "data", Map.of(
                        "data", filas,
                        "total", total,
                        "current_page", pagina,
                        "per_page", POR_PAGINA,
                        "last_page", Math.max(1, (int) Math.ceil(total / (double) POR_PAGINA))),

                "resumen", Map.of("registros", total, "unidades", unidades));
    }

    /**
     * Un equipo vuelve a Activo y deja movimiento; un accesorio devuelve sus
     * unidades a la ubicación de la que salieron. En ambos casos borra la baja.
     */
    @Transactional
    public Map<String, Object> restaurar(Integer idBaja) {
        Map<String, Object> baja = repositorio.buscarParaRestaurar(idBaja);
        if (baja == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "El registro de baja no existe.");
        }

        if (TIPO_ACTIVO.equals(baja.get("tipo_item"))) {
            restaurarEquipo(baja.get("id_original"), idBaja);
        } else {
            restaurarAccesorio(baja);
        }

        repositorio.borrarBaja(idBaja);
        return Map.of("success", true, "mensaje", "Elemento restaurado exitosamente al inventario.");
    }

    private void restaurarEquipo(Object idElemento, Integer idBaja) {
        if (repositorio.reactivarEquipo(idElemento) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "El equipo ya no existe en el inventario.");
        }
        repositorio.registrarMovimientoRestauracion(idElemento, idBaja);
    }

    private void restaurarAccesorio(Map<String, Object> baja) {
        Integer idAccesorio = (Integer) baja.get("id_accesorio");
        Integer codUbicacion = (Integer) baja.get("cod_ubi_elemento");
        Integer cantidad = (Integer) baja.get("cantidad");

        boolean sigueExistiendo = idAccesorio != null && codUbicacion != null
                && repositorio.accesorioYUbicacionExisten(idAccesorio, codUbicacion);
        if (!sigueExistiendo) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "No se puede restaurar: el accesorio o la ubicación ya no existen.");
        }

        repositorio.devolverStock(idAccesorio, codUbicacion, cantidad);
        repositorio.sumarTotalesAccesorio(idAccesorio, cantidad);
    }
}
