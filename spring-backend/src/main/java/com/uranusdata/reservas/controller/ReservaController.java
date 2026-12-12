package com.uranusdata.reservas.controller;

import com.uranusdata.reservas.dto.ActualizarReservaRequest;
import com.uranusdata.reservas.dto.CrearReservaRequest;
import com.uranusdata.reservas.service.ReservaService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Casos de uso de reservas propios del docente autenticado. */
@RestController
public class ReservaController {
    private final ReservaService reservas;
    public ReservaController(ReservaService reservas) { this.reservas=reservas; }

    @GetMapping("/mis-reserva") @PreAuthorize("hasRole('Docente')")
    public Map<String,Object> misReservas(Authentication auth) {
        return Map.of("success",true,"data",reservas.listarPropias(auth.getName()));
    }

    @PostMapping("/mis-reserva") @PreAuthorize("hasRole('Docente')") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> crear(@RequestBody CrearReservaRequest request,Authentication auth) {
        return reservas.crear(auth.getName(),request);
    }

    @PutMapping("/mis-reserva/{id}") @PreAuthorize("hasRole('Docente')")
    public Map<String,Object> actualizar(@PathVariable Integer id,@RequestBody ActualizarReservaRequest request,Authentication auth) {
        return reservas.actualizar(id,auth.getName(),request);
    }

    @DeleteMapping("/mis-reserva/{id}") @PreAuthorize("hasRole('Docente')")
    public Map<String,Object> cancelar(@PathVariable Integer id,Authentication auth) {
        return reservas.cancelar(id,auth.getName());
    }
}
