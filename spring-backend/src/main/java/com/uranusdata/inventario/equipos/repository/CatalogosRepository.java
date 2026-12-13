package com.uranusdata.inventario.equipos.repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Marcas, tipos y ubicaciones. Su SQL vive aquí: antes estaba dentro del
 * controlador, que no debe tocar la base.
 */
@Repository
public class CatalogosRepository {

    private final JdbcTemplate jdbc;

    public CatalogosRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Marcas

    public List<Map<String, Object>> listarMarcas() {
        return jdbc.queryForList("SELECT cod_marca, marca FROM marca ORDER BY marca");
    }

    public boolean existeMarcaConNombre(String nombre) {
        return existe("SELECT EXISTS(SELECT 1 FROM marca WHERE lower(btrim(marca)) = lower(btrim(?)))", nombre);
    }

    public Map<String, Object> insertarMarca(String nombre) {
        return jdbc.queryForMap("INSERT INTO marca(marca) VALUES(?) RETURNING cod_marca, marca", nombre);
    }

    public boolean marcaEnUso(Integer id) {
        return existe("""
                SELECT EXISTS(SELECT 1 FROM inventario WHERE cod_marca = ?)
                    OR EXISTS(SELECT 1 FROM inventario_accesorios WHERE cod_marca = ?)""", id, id);
    }

    public int borrarMarca(Integer id) {
        return jdbc.update("DELETE FROM marca WHERE cod_marca = ?", id);
    }

    // Tipos de elemento

    public boolean existeTipoConNombre(String nombre) {
        return existe("SELECT EXISTS(SELECT 1 FROM tipo_elemento WHERE lower(btrim(tipo)) = lower(btrim(?)))", nombre);
    }

    /** Igual que el anterior, pero ignorando el tipo que se está editando. */
    public boolean existeOtroTipoConNombre(String nombre, Integer id) {
        return existe("""
                SELECT EXISTS(SELECT 1 FROM tipo_elemento
                    WHERE lower(btrim(tipo)) = lower(btrim(?)) AND cod_tipo_elemento <> ?)""", nombre, id);
    }

    public Map<String, Object> insertarTipo(String nombre) {
        return jdbc.queryForMap(
                "INSERT INTO tipo_elemento(tipo) VALUES(?) RETURNING cod_tipo_elemento, tipo", nombre);
    }

    public int actualizarTipo(Integer id, String nombre) {
        return jdbc.update("UPDATE tipo_elemento SET tipo = ? WHERE cod_tipo_elemento = ?", nombre, id);
    }

    public boolean tipoEnUso(Integer id) {
        return existe("""
                SELECT EXISTS(SELECT 1 FROM inventario WHERE cod_tipo_elemento = ?)
                    OR EXISTS(SELECT 1 FROM inventario_accesorios WHERE cod_tipo_elemento = ?)""", id, id);
    }

    public int borrarTipo(Integer id) {
        return jdbc.update("DELETE FROM tipo_elemento WHERE cod_tipo_elemento = ?", id);
    }

    // Ubicaciones

    public Optional<Map<String, Object>> buscarUbicacionPorNombre(String nombre) {
        List<Map<String, Object>> filas = jdbc.queryForList("""
                SELECT cod_ubi_elemento, ubicacion FROM ubi_elemento
                WHERE lower(btrim(ubicacion)) = lower(btrim(?))""", nombre);
        return filas.isEmpty() ? Optional.empty() : Optional.of(filas.get(0));
    }

    public Map<String, Object> insertarUbicacion(String nombre) {
        return jdbc.queryForMap(
                "INSERT INTO ubi_elemento(ubicacion) VALUES(?) RETURNING cod_ubi_elemento, ubicacion", nombre);
    }

    public boolean ubicacionEnUso(Integer id) {
        return existe("""
                SELECT EXISTS(SELECT 1 FROM inventario WHERE cod_ubi_elemento = ?)
                    OR EXISTS(SELECT 1 FROM stock_accesorios WHERE cod_ubi_elemento = ?)""", id, id);
    }

    public int borrarUbicacion(Integer id) {
        return jdbc.update("DELETE FROM ubi_elemento WHERE cod_ubi_elemento = ?", id);
    }


    private boolean existe(String sql, Object... argumentos) {
        return Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class, argumentos));
    }
}
