package com.uranusdata.inventario.equipos.controller;

import com.uranusdata.inventario.equipos.service.HistorialBajasService;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/inventario")
public class HistorialBajasController {

    // La baja de accesorios NO vive aquí: la sirve
    // inventario/accesorios/controller/BajaAccesorioController, que usa el
    // servicio y el repositorio del módulo de accesorios. Tener las dos
    // declarando POST /inventario/accesorios/{idStock}/dar-de-baja impedía
    // arrancar la aplicación con «Ambiguous mapping».

    private final HistorialBajasService historialBajas;

    public HistorialBajasController(HistorialBajasService historialBajas) {
        this.historialBajas = historialBajas;
    }

    @GetMapping("/historial-bajas-general")
    public Map<String, Object> historial(@RequestParam(required = false) String tipo,
            @RequestParam(required = false) Integer page) {
        return historialBajas.historial(tipo, page);
    }

    @PostMapping("/historial-bajas-general/{id}/restaurar")
    @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    public Map<String, Object> restaurar(@PathVariable Integer id) {
        return historialBajas.restaurar(id);
    }
}
