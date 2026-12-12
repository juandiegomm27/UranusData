package com.uranusdata.reservas.controller;

import com.uranusdata.reservas.service.ReservaService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Consultas del catálogo disponible para crear reservas. */
@RestController
public class CatalogoReservaController {
    private final ReservaService reservas;
    public CatalogoReservaController(ReservaService reservas) { this.reservas=reservas; }

    @GetMapping("/catalogo/tipos-elemento")
    public Map<String,Object> tipos() { return Map.of("success",true,"data",reservas.tiposElemento()); }

    @GetMapping("/catalogo/elementos-disponibles")
    public Map<String,Object> equipos(@RequestParam(required=false) String search,@RequestParam(required=false) String tipo) {
        return Map.of("success",true,"data",reservas.equiposDisponibles(search,tipo));
    }

    @GetMapping("/catalogo/accesorios-disponibles")
    public Map<String,Object> accesorios(@RequestParam(required=false) String search,@RequestParam(required=false) String tipo) {
        return Map.of("success",true,"data",reservas.accesoriosDisponibles(search,tipo));
    }
}
