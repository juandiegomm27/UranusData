package com.uranusdata.mantenimiento.controller;

import com.uranusdata.mantenimiento.dto.CompletarMantenimientoRequest;
import com.uranusdata.mantenimiento.dto.MantenimientoResponse;
import com.uranusdata.mantenimiento.dto.OpcionesMantenimientoResponse;
import com.uranusdata.mantenimiento.service.MantenimientoService;
import com.uranusdata.shared.web.ApiResponse;
import com.uranusdata.shared.web.PaginatedResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mantenimiento de equipos. Rutas finales:
 *
 * <pre>
 * GET /api/mantenimiento
 * GET /api/mantenimiento/opciones
 * PUT /api/mantenimiento/{id}/completar
 * </pre>
 *
 * El alta de un reporte no está aquí: es POST /api/inventario/{id}/mantenimiento,
 * en EquipoController, porque se dispara desde la ficha del equipo.
 *
 * Gerente y Técnico entran a todo: el Gerente supervisa (CU-MAN-02) y el Técnico
 * ejecuta (CU-MAN-03), y el Gerente también cierra cuando no hay técnico de turno,
 * igual que ya podía enviar un equipo a mantenimiento.
 */
@RestController
@RequestMapping("/mantenimiento")
@PreAuthorize("hasAnyRole('Tecnico','Gerente')")
public class MantenimientoController {

    private final MantenimientoService mantenimiento;

    public MantenimientoController(MantenimientoService mantenimiento) {
        this.mantenimiento = mantenimiento;
    }

    @GetMapping
    public PaginatedResponse<MantenimientoResponse> listar(
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) Integer estado,
            @RequestParam(required = false) Integer tipo,
            @RequestParam(required = false) String fecha,
            @RequestParam(required = false) Integer page,
            @RequestParam(name = "per_page", required = false) Integer perPage) {

        return PaginatedResponse.de(
                mantenimiento.listar(busqueda, estado, tipo, fecha, page, perPage),
                "Mantenimientos obtenidos correctamente");
    }

    @GetMapping("/opciones")
    public OpcionesMantenimientoResponse opciones() {
        return mantenimiento.opciones();
    }

    @PutMapping("/{id}/completar")
    public ApiResponse<MantenimientoResponse> completar(@PathVariable Integer id,
            @Valid @RequestBody CompletarMantenimientoRequest body, Authentication auth) {

        return ApiResponse.ok(
                mantenimiento.completar(id, body.observaciones(), body.codEstadoMantenimiento(), auth.getName()),
                "Mantenimiento actualizado correctamente");
    }
}
