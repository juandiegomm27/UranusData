package com.uranusdata.inventario.equipos.repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Historial de bajas, que junta equipos y accesorios. El
 * {@code CAST(? AS varchar) IS NULL} sirve el mismo SQL con filtro y sin él.
 */
@Repository
public class HistorialBajasRepository {

    /** Columnas que hacen falta para restaurar una baja. */
    private static final List<String> COLUMNAS_BAJA =
            List.of("tipo_item", "id_original", "id_accesorio", "cantidad", "cod_ubi_elemento");

    private final JdbcTemplate jdbc;

    public HistorialBajasRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long contar(String filtro) {
        return jdbc.queryForObject("""
                SELECT count(*) FROM historial_bajas_general
                WHERE CAST(? AS varchar) IS NULL OR tipo_item = ?""", Long.class, filtro, filtro);
    }

    public long sumarUnidades(String filtro) {
        return jdbc.queryForObject("""
                SELECT COALESCE(sum(cantidad), 0) FROM historial_bajas_general
                WHERE CAST(? AS varchar) IS NULL OR tipo_item = ?""", Long.class, filtro, filtro);
    }

    public List<Map<String, Object>> listar(String filtro, int limite, int desplazamiento) {
        return jdbc.queryForList("""
                SELECT * FROM historial_bajas_general
                WHERE CAST(? AS varchar) IS NULL OR tipo_item = ?
                ORDER BY fecha_baja DESC, id_baja DESC
                LIMIT ? OFFSET ?""", filtro, filtro, limite, desplazamiento);
    }

    /** Bloquea la fila mientras se restaura, para que no la tomen dos a la vez. */
    public Map<String, Object> buscarParaRestaurar(Integer idBaja) {
        return jdbc.query("SELECT * FROM historial_bajas_general WHERE id_baja = ? FOR UPDATE", rs -> {
            if (!rs.next()) {
                return null;
            }
            Map<String, Object> fila = new HashMap<>();
            for (String columna : COLUMNAS_BAJA) {
                fila.put(columna, rs.getObject(columna));
            }
            return fila;
        }, idBaja);
    }

    public int reactivarEquipo(Object idElemento) {
        return jdbc.update("UPDATE inventario SET cod_estado_elemento = 1 WHERE id_elemento = ?", idElemento);
    }

    public void registrarMovimientoRestauracion(Object idElemento, Integer idBaja) {
        jdbc.update("""
                INSERT INTO inventario_movimientos(id_elemento, tipo, descripcion, datos)
                VALUES(?, 'restauracion', 'Activo restaurado desde historial',
                       jsonb_build_object('id_baja', ?))""", idElemento, idBaja);
    }

    public boolean accesorioYUbicacionExisten(Integer idAccesorio, Integer codUbicacion) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM inventario_accesorios WHERE id_accesorio = ?)
                   AND EXISTS(SELECT 1 FROM ubi_elemento WHERE cod_ubi_elemento = ?)""",
                Boolean.class, idAccesorio, codUbicacion));
    }

    /** Devuelve las unidades a su ubicación; si ya hay stock ahí, lo suma. */
    public void devolverStock(Integer idAccesorio, Integer codUbicacion, Integer cantidad) {
        jdbc.update("""
                INSERT INTO stock_accesorios(id_accesorio, cod_ubi_elemento, cantidad_total, cantidad_disponible)
                VALUES(?, ?, ?, ?)
                ON CONFLICT(id_accesorio, cod_ubi_elemento) DO UPDATE SET
                    cantidad_total = stock_accesorios.cantidad_total + EXCLUDED.cantidad_total,
                    cantidad_disponible = stock_accesorios.cantidad_disponible + EXCLUDED.cantidad_disponible""",
                idAccesorio, codUbicacion, cantidad, cantidad);
    }

    public void sumarTotalesAccesorio(Integer idAccesorio, Integer cantidad) {
        jdbc.update("""
                UPDATE inventario_accesorios
                SET cantidad_total = cantidad_total + ?, cantidad_disponible = cantidad_disponible + ?
                WHERE id_accesorio = ?""", cantidad, cantidad, idAccesorio);
    }

    public void borrarBaja(Integer idBaja) {
        jdbc.update("DELETE FROM historial_bajas_general WHERE id_baja = ?", idBaja);
    }
}
