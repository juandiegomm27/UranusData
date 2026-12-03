package com.uranusdata.dashboard;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Arma los números del panel de inicio con consultas SQL directas:
 * son solo conteos y agrupaciones, no necesitan entidades.
 */
@Service
public class DashboardService {

    private static final int STOCK_BAJO_MAXIMO = 5;

    private final JdbcTemplate jdbc;

    public DashboardService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> resumen() {

        // Tarjetas: estados 1 = Activo y 3 = Mantenimiento (tabla estado_elemento)
        Map<String, Object> conteos = jdbc.queryForMap("""
                SELECT count(*) AS total,
                       count(*) FILTER (WHERE cod_estado_elemento = 1) AS activos,
                       count(*) FILTER (WHERE cod_estado_elemento = 3) AS en_mantenimiento
                FROM inventario
                """);

        Long accesorios = jdbc.queryForObject(
                "SELECT COALESCE(SUM(cantidad_total), 0) FROM inventario_accesorios", Long.class);

        // Donut: cuántos equipos hay en cada estado (incluye los estados con 0)
        List<Map<String, Object>> porEstado = jdbc.queryForList("""
                SELECT e.estado AS name, count(i.id_elemento) AS value
                FROM estado_elemento e
                LEFT JOIN inventario i ON i.cod_estado_elemento = e.cod_estado_elemento
                GROUP BY e.cod_estado_elemento, e.estado
                ORDER BY e.cod_estado_elemento
                """);

        // Barras: altas y bajas por mes del año actual
        List<Map<String, Object>> porMes = jdbc.queryForList("""
                SELECT extract(month FROM fecha)::int AS mes,
                       count(*) FILTER (WHERE lower(tipo) = 'alta') AS altas,
                       count(*) FILTER (WHERE lower(tipo) = 'baja') AS bajas
                FROM inventario_movimientos
                WHERE fecha >= date_trunc('year', now())
                GROUP BY 1
                ORDER BY 1
                """);

        // Tabla: los 5 movimientos más recientes
        List<Map<String, Object>> ultimos = jdbc.queryForList("""
                SELECT m.id_movimiento, m.fecha, m.tipo, m.descripcion, m.usuario,
                       i.cod_elemento, i.nombre_elemento
                FROM inventario_movimientos m
                JOIN inventario i ON i.id_elemento = m.id_elemento
                ORDER BY m.fecha DESC, m.id_movimiento DESC
                LIMIT 5
                """);

        // Lista: accesorios con pocas unidades en una ubicación
        List<Map<String, Object>> stockBajo = jdbc.queryForList("""
                SELECT a.nombre, u.ubicacion, s.cantidad_disponible AS cantidad
                FROM stock_accesorios s
                JOIN inventario_accesorios a ON a.id_accesorio = s.id_accesorio
                JOIN ubi_elemento u ON u.cod_ubi_elemento = s.cod_ubi_elemento
                WHERE s.cantidad_disponible <= ?
                ORDER BY s.cantidad_disponible, a.nombre
                LIMIT 5
                """, STOCK_BAJO_MAXIMO);

        Map<String, Object> inventario = new LinkedHashMap<>();
        inventario.put("total", conteos.get("total"));
        inventario.put("activos", conteos.get("activos"));
        inventario.put("en_mantenimiento", conteos.get("en_mantenimiento"));
        inventario.put("accesorios", accesorios);
        inventario.put("distribucion_estado", porEstado);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("inventario", inventario);
        respuesta.put("movimientos_mensuales", porMes);
        respuesta.put("ultimos_movimientos", ultimos);
        respuesta.put("accesorios_stock_bajo", stockBajo);
        return respuesta;
    }
}
