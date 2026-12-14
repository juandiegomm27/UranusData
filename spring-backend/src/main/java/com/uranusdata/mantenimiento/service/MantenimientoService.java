package com.uranusdata.mantenimiento.service;

import com.uranusdata.inventario.equipos.service.EquipoService;
import com.uranusdata.mantenimiento.dto.MantenimientoResponse;
import com.uranusdata.mantenimiento.dto.OpcionesMantenimientoResponse;
import com.uranusdata.mantenimiento.repository.MantenimientoRepository;
import com.uranusdata.shared.web.ApiException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mantenimiento de equipos: CU-MAN-02 (consultar) y CU-MAN-03 (cerrar).
 *
 * El alta del reporte, CU-MAN-01, no está aquí: vive en
 * {@link EquipoService#enviarMantenimiento} porque nace desde el inventario,
 * donde se elige el equipo, y allí ya valida reservas y cambia el estado.
 */
@Service
public class MantenimientoService {

    /** Los mismos códigos que la tabla estado_mantenimiento y que la vista. */
    public static final int PENDIENTE = 1;
    public static final int EN_PROCESO = 2;
    public static final int FINALIZADO = 3;
    public static final int DADO_DE_BAJA = 4;

    private static final int POR_PAGINA_POR_DEFECTO = 10;
    private static final int MAXIMO_POR_PAGINA = 100;

    private final MantenimientoRepository mantenimientos;
    private final EquipoService equipos;

    public MantenimientoService(MantenimientoRepository mantenimientos, EquipoService equipos) {
        this.mantenimientos = mantenimientos;
        this.equipos = equipos;
    }

    @Transactional(readOnly = true)
    public Page<MantenimientoResponse> listar(String busqueda, Integer estado, Integer tipo, String fecha,
            Integer pagina, Integer porPagina) {

        int tamano = (porPagina == null || porPagina < 1)
                ? POR_PAGINA_POR_DEFECTO
                : Math.min(porPagina, MAXIMO_POR_PAGINA);
        int indice = (pagina == null || pagina < 1) ? 0 : pagina - 1;

        String busquedaFiltro = enBlancoEsNulo(busqueda);
        LocalDate fechaFiltro = aFecha(fecha);

        long total = mantenimientos.contar(busquedaFiltro, estado, tipo, fechaFiltro);
        PageRequest peticion = PageRequest.of(indice, tamano);

        // Una página más allá del final no es un error: devolvemos la lista
        // vacía con el total real, para que el paginador del frontend sepa
        // cuántas páginas hay y pueda volver atrás.
        if (indice * (long) tamano >= total) {
            return new PageImpl<>(List.of(), peticion, total);
        }

        List<MantenimientoResponse> filas = mantenimientos.listar(
                busquedaFiltro, estado, tipo, fechaFiltro, tamano, indice * tamano);

        return new PageImpl<>(filas, peticion, total);
    }

    @Transactional(readOnly = true)
    public OpcionesMantenimientoResponse opciones() {
        return mantenimientos.opciones();
    }

    /**
     * Cierra o mueve un reporte y arrastra el estado del equipo, que es lo que
     * da sentido a la acción:
     *
     * <ul>
     * <li>Finalizado: el equipo vuelve a Activo y queda prestable.</li>
     * <li>Dado de baja: el equipo se retira con su instantánea restaurable.</li>
     * <li>En proceso: solo se guardan las observaciones; el equipo sigue en
     * mantenimiento porque el trabajo no ha terminado.</li>
     * </ul>
     */
    @Transactional
    public MantenimientoResponse completar(Integer id, String observaciones, Integer codEstado, String documento) {
        MantenimientoResponse reporte = mantenimientos.buscar(id);

        if (reporte == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Mantenimiento no encontrado.");
        }

        if (reporte.codEstadoMantenimiento() == FINALIZADO || reporte.codEstadoMantenimiento() == DADO_DE_BAJA) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Este mantenimiento ya está cerrado y no admite más cambios.");
        }

        if (codEstado == PENDIENTE) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Un mantenimiento no puede volver a Pendiente: ya quedó constancia de que se atendió.");
        }

        if (codEstado != EN_PROCESO && codEstado != FINALIZADO && codEstado != DADO_DE_BAJA) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "El estado de mantenimiento no existe.");
        }

        if (!mantenimientos.existeEstado(codEstado)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "El estado de mantenimiento no existe.");
        }

        String texto = observaciones.trim();

        // El equipo se toca antes de cerrar el reporte: si la baja o el regreso
        // a Activo fallan, la transacción se deshace y el reporte no queda
        // marcado como resuelto sobre un equipo que no se movió.
        if (codEstado == FINALIZADO) {
            equipos.devolverDeMantenimiento(reporte.idElemento(), documento, texto);
        } else if (codEstado == DADO_DE_BAJA) {
            equipos.darDeBajaDesdeMantenimiento(reporte.idElemento(),
                    "Baja tras mantenimiento #" + id + ": " + texto, documento);
        }

        mantenimientos.cerrar(id, texto, codEstado);

        return mantenimientos.buscar(id);
    }

    private static String enBlancoEsNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    /** La vista manda la fecha como yyyy-MM-dd; cualquier otra cosa es un 422. */
    private static LocalDate aFecha(String fecha) {
        String limpia = enBlancoEsNulo(fecha);

        if (limpia == null) {
            return null;
        }

        try {
            return LocalDate.parse(limpia);
        } catch (DateTimeParseException e) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "La fecha debe venir como yyyy-MM-dd.");
        }
    }
}
