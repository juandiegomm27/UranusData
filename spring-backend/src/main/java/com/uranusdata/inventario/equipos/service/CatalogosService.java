package com.uranusdata.inventario.equipos.service;

import com.uranusdata.inventario.equipos.repository.CatalogosRepository;
import com.uranusdata.shared.web.ApiException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dos reglas valen para los tres catálogos: el nombre es obligatorio y de 100
 * caracteres como mucho, y no se borra nada que esté en uso.
 */
@Service
public class CatalogosService {

    private static final int LARGO_MAXIMO = 100;

    private final CatalogosRepository repositorio;

    public CatalogosService(CatalogosRepository repositorio) {
        this.repositorio = repositorio;
    }

    // Marcas

    public List<Map<String, Object>> listarMarcas() {
        return repositorio.listarMarcas();
    }

    @Transactional
    public Map<String, Object> crearMarca(String nombreCrudo) {
        String nombre = limpiar(nombreCrudo, "marca");
        if (repositorio.existeMarcaConNombre(nombre)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Ya existe una marca con ese nombre.");
        }
        Map<String, Object> fila = repositorio.insertarMarca(nombre);
        return Map.of("success", true, "marca", fila, "data", fila);
    }

    @Transactional
    public Map<String, Object> borrarMarca(Integer id) {
        if (repositorio.marcaEnUso(id)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No se puede eliminar: la marca está en uso.");
        }
        exigirQueBorro(repositorio.borrarMarca(id), "Marca no encontrada.");
        return ok("Marca eliminada.");
    }

    // Tipos de elemento

    @Transactional
    public Map<String, Object> crearTipo(String nombreCrudo) {
        String nombre = limpiar(nombreCrudo, "tipo");
        if (repositorio.existeTipoConNombre(nombre)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Ya existe un tipo con ese nombre.");
        }
        Map<String, Object> fila = repositorio.insertarTipo(nombre);
        return Map.of("success", true, "tipo", fila, "data", fila);
    }

    @Transactional
    public Map<String, Object> actualizarTipo(Integer id, String nombreCrudo) {
        String nombre = limpiar(nombreCrudo, "tipo");
        if (repositorio.existeOtroTipoConNombre(nombre, id)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Ya existe un tipo con ese nombre.");
        }
        exigirQueBorro(repositorio.actualizarTipo(id, nombre), "Tipo no encontrado.");
        return ok("Tipo actualizado.");
    }

    @Transactional
    public Map<String, Object> borrarTipo(Integer id) {
        if (repositorio.tipoEnUso(id)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No se puede eliminar: el tipo está en uso.");
        }
        exigirQueBorro(repositorio.borrarTipo(id), "Tipo no encontrado.");
        return ok("Tipo eliminado.");
    }

    // Ubicaciones

    /** Si la ubicación ya existe se reutiliza en vez de duplicarla. */
    @Transactional
    public Map<String, Object> crearUbicacion(String nombreCrudo) {
        String nombre = limpiar(nombreCrudo, "ubicación");
        Map<String, Object> fila = repositorio.buscarUbicacionPorNombre(nombre)
                .orElseGet(() -> repositorio.insertarUbicacion(nombre));
        return Map.of("success", true, "ubicacion", fila, "data", fila);
    }

    @Transactional
    public Map<String, Object> borrarUbicacion(Integer id) {
        if (repositorio.ubicacionEnUso(id)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "No se puede eliminar: la ubicación tiene inventario asociado.");
        }
        exigirQueBorro(repositorio.borrarUbicacion(id), "Ubicación no encontrada.");
        return ok("Ubicación eliminada.");
    }

    private static String limpiar(String valor, String campo) {
        String nombre = valor == null ? "" : valor.trim();
        if (nombre.isBlank() || nombre.length() > LARGO_MAXIMO) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "La " + campo + " es obligatoria y debe tener máximo " + LARGO_MAXIMO + " caracteres.");
        }
        return nombre;
    }

    private static void exigirQueBorro(int filasAfectadas, String mensajeSiNo) {
        if (filasAfectadas == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, mensajeSiNo);
        }
    }

    private static Map<String, Object> ok(String mensaje) {
        return Map.of("success", true, "mensaje", mensaje);
    }
}
