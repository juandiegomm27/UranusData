package com.uranusdata.dashboard.repository;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Consultas del panel. Van en SQL directo y no por entidades porque son
 * conteos sobre varias tablas: no hay un agregado que las represente.
 */
@Repository
public class DashboardRepository {

    private final JdbcTemplate jdbc;

    public DashboardRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Tarjetas superiores. Estados 1 = Activo y 3 = Mantenimiento (tabla estado_elemento). */
    public Map<String, Object> conteosDeInventario() {
        return jdbc.queryForMap("""
                SELECT count(*) AS total,
                       count(*) FILTER (WHERE cod_estado_elemento = 1) AS activos,
                       count(*) FILTER (WHERE cod_estado_elemento = 3) AS en_mantenimiento
                FROM inventario
                """);
    }

    public Long totalUnidadesDeAccesorios() {
        return jdbc.queryForObject(
                "SELECT COALESCE(SUM(cantidad_total), 0) FROM inventario_accesorios", Long.class);
    }

    /** Donut: cuántos equipos hay en cada estado, incluidos los estados con cero. */
    public List<Map<String, Object>> equiposPorEstado() {
        return jdbc.queryForList("""
                SELECT e.estado AS name, count(i.id_elemento) AS value
                FROM estado_elemento e
                LEFT JOIN inventario i ON i.cod_estado_elemento = e.cod_estado_elemento
                GROUP BY e.cod_estado_elemento, e.estado
                ORDER BY e.cod_estado_elemento
                """);
    }

    /** Barras: altas y bajas por mes del año actual. */
    public List<Map<String, Object>> movimientosPorMes() {
        return jdbc.queryForList("""
                SELECT extract(month FROM fecha)::int AS mes,
                       count(*) FILTER (WHERE lower(tipo) = 'alta') AS altas,
                       count(*) FILTER (WHERE lower(tipo) = 'baja') AS bajas
                FROM inventario_movimientos
                WHERE fecha >= date_trunc('year', now())
                GROUP BY 1
                ORDER BY 1
                """);
    }

    public List<Map<String, Object>> ultimosMovimientos(int limite) {
        return jdbc.queryForList("""
                SELECT m.id_movimiento, m.fecha, m.tipo, m.descripcion, m.usuario,
                       i.cod_elemento, i.nombre_elemento
                FROM inventario_movimientos m
                JOIN inventario i ON i.id_elemento = m.id_elemento
                ORDER BY m.fecha DESC, m.id_movimiento DESC
                LIMIT ?
                """, limite);
    }

    /** Accesorios a los que les quedan pocas unidades en alguna ubicación. */
    public List<Map<String, Object>> accesoriosConStockBajo(int maximo, int limite) {
        return jdbc.queryForList("""
                SELECT a.nombre, u.ubicacion, s.cantidad_disponible AS cantidad
                FROM stock_accesorios s
                JOIN inventario_accesorios a ON a.id_accesorio = s.id_accesorio
                JOIN ubi_elemento u ON u.cod_ubi_elemento = s.cod_ubi_elemento
                WHERE s.cantidad_disponible <= ?
                ORDER BY s.cantidad_disponible, a.nombre
                LIMIT ?
                """, maximo, limite);
    }
}
