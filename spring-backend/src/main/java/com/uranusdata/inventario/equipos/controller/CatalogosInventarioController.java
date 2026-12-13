package com.uranusdata.inventario.equipos.controller;

import com.uranusdata.inventario.equipos.service.CatalogosService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Catálogos que administran los formularios de inventario. */
@RestController
public class CatalogosInventarioController {

    private final CatalogosService catalogos;

    public CatalogosInventarioController(CatalogosService catalogos) {
        this.catalogos = catalogos;
    }

    /** Los tres catálogos comparten cuerpo: solo viene lleno el campo que toca. */
    public record Texto(String marca, String tipo, String ubicacion) {
    }

    // Marcas

    @GetMapping("/marcas")
    public List<Map<String, Object>> marcas() {
        return catalogos.listarMarcas();
    }

    @PostMapping("/marcas")
    @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearMarca(@RequestBody Texto datos) {
        return catalogos.crearMarca(datos.marca());
    }

    @DeleteMapping("/marcas/{id}")
    @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    public Map<String, Object> borrarMarca(@PathVariable Integer id) {
        return catalogos.borrarMarca(id);
    }

    // Tipos de elemento

    @PostMapping("/tipos-elemento")
    @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearTipo(@RequestBody Texto datos) {
        return catalogos.crearTipo(datos.tipo());
    }

    @PutMapping("/tipos-elemento/{id}")
    @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    public Map<String, Object> actualizarTipo(@PathVariable Integer id, @RequestBody Texto datos) {
        return catalogos.actualizarTipo(id, datos.tipo());
    }

    @DeleteMapping("/tipos-elemento/{id}")
    @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    public Map<String, Object> borrarTipo(@PathVariable Integer id) {
        return catalogos.borrarTipo(id);
    }

    // Ubicaciones

    @PostMapping("/ubicaciones")
    @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearUbicacion(@RequestBody Texto datos) {
        return catalogos.crearUbicacion(datos.ubicacion());
    }

    @DeleteMapping("/ubicaciones/{id}")
    @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    public Map<String, Object> borrarUbicacion(@PathVariable Integer id) {
        return catalogos.borrarUbicacion(id);
    }
}
