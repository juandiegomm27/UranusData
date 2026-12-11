package com.uranusdata.reservas.controller;

import com.uranusdata.reservas.dto.DecisionReservaRequest;
import com.uranusdata.reservas.service.ReservaService;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Revisión de solicitudes por parte del Técnico y el Gerente. */
@RestController
public class GestionReservasController {
    private final ReservaService reservas;
    public GestionReservasController(ReservaService reservas) { this.reservas=reservas; }

    @GetMapping("/reservas") @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    public Map<String,Object> listar(@RequestParam(required=false) Integer estado) {
        return Map.of("success",true,"data",reservas.listarTodas(estado));
    }

    @PatchMapping("/reservas/{id}/estado") @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    public Map<String,Object> decidir(@PathVariable Integer id,@RequestBody DecisionReservaRequest request) {
        return reservas.decidir(id,request==null?null:request.num_estado());
    }
}
