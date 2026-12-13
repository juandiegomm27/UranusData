package com.uranusdata.reservas.controller;

import com.uranusdata.reservas.dto.ReservaRequests.Decision;
import com.uranusdata.reservas.dto.ReservaRequests.Solicitud;
import com.uranusdata.reservas.service.ReservaService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Flujo de solicitudes de reserva: el Docente solicita; el Técnico o el Gerente revisa. */
@RestController
public class ReservaController {

    private final ReservaService reservas;

    public ReservaController(ReservaService reservas) {
        this.reservas = reservas;
    }

    // ---------- Catálogo de lo que se puede reservar ----------

    @GetMapping("/catalogo/tipos-elemento")
    public Map<String, Object> tipos() {
        return Map.of("success", true, "data", reservas.tipos());
    }

    @GetMapping("/catalogo/elementos-disponibles")
    public Map<String, Object> elementos(@RequestParam(required = false) String search,
                                         @RequestParam(required = false) String tipo) {
        return Map.of("success", true, "data", reservas.equiposDisponibles(search, tipo));
    }

    @GetMapping("/catalogo/accesorios-disponibles")
    public Map<String, Object> accesorios(@RequestParam(required = false) String search,
                                          @RequestParam(required = false) String tipo) {
        return Map.of("success", true, "data", reservas.accesoriosDisponibles(search, tipo));
    }

    // ---------- Las reservas de quien entró ----------

    @GetMapping("/mis-reserva")
    @PreAuthorize("hasRole('Docente')")
    public Map<String, Object> misReservas(Authentication auth) {
        return Map.of("success", true, "data", reservas.misReservas(auth.getName()));
    }

    @PostMapping("/mis-reserva")
    @PreAuthorize("hasRole('Docente')")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crear(@RequestBody Solicitud solicitud, Authentication auth) {
        Integer id = reservas.crear(solicitud, auth.getName());
        return Map.of("success", true,
                "mensaje", "Solicitud de reserva enviada al técnico.",
                "data", Map.of("id_Reserva", id));
    }

    @PutMapping("/mis-reserva/{id}")
    @PreAuthorize("hasRole('Docente')")
    public Map<String, Object> actualizar(@PathVariable Integer id,
                                          @RequestBody Solicitud solicitud,
                                          Authentication auth) {
        reservas.actualizar(id, solicitud, auth.getName());
        return Map.of("success", true, "mensaje", "Reserva actualizada.");
    }

    @DeleteMapping("/mis-reserva/{id}")
    @PreAuthorize("hasRole('Docente')")
    public Map<String, Object> cancelar(@PathVariable Integer id, Authentication auth) {
        reservas.cancelar(id, auth.getName());
        return Map.of("success", true, "mensaje", "Reserva cancelada.");
    }

    // ---------- Revisión del Técnico y el Gerente ----------

    @GetMapping("/reservas")
    @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    public Map<String, Object> todas(@RequestParam(required = false) Integer estado) {
        return Map.of("success", true, "data", reservas.todas(estado));
    }

    @PatchMapping("/reservas/{id}/estado")
    @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    public Map<String, Object> decidir(@PathVariable Integer id, @RequestBody Decision decision) {
        return Map.of("success", true, "mensaje", reservas.decidir(id, decision));
    }
}
