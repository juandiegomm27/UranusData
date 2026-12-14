package com.uranusdata.mantenimiento.repository;

import com.uranusdata.mantenimiento.dto.MantenimientoResponse;
import com.uranusdata.mantenimiento.dto.OpcionesMantenimientoResponse;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * Consultas del módulo de mantenimiento. Igual que en historial de bajas, el
 * truco {@code CAST(? AS tipo) IS NULL} sirve el mismo SQL con filtro y sin él,
 * en vez de ir concatenando trozos de WHERE.
 */
@Repository
public class MantenimientoRepository {

    private static final String COLUMNAS = """
            SELECT m.id_mantenimiento,
                   m.fecha,
                   m.cod_tipo_mantenimiento,
                   tm.tipo   AS tipo_mantenimiento,
                   m.cod_estado_mantenimiento,
                   em.estado AS estado_mantenimiento,
                   m.id_elemento,
                   m.elemento,
                   m.serial,
                   m.descripcion,
                   m.observaciones,
                   m.documento,
                   u.nombre || ' ' || u.apellido AS tecnico
            """;

    /**
     * La búsqueda mira nombre, serial y descripción, y además acepta el número
     * de reporte: en la tabla la primera columna es «#12» y es lo primero que
     * alguien copia para buscarlo.
     */
    private static final String DESDE = """
            FROM mantenimiento m
            JOIN tipo_mantenimiento   tm ON tm.cod_tipo_mantenimiento   = m.cod_tipo_mantenimiento
            JOIN estado_mantenimiento em ON em.cod_estado_mantenimiento = m.cod_estado_mantenimiento
            JOIN usuario               u ON u.documento                 = m.documento
            WHERE (CAST(? AS varchar) IS NULL
                   OR m.elemento    ILIKE ?
                   OR m.serial      ILIKE ?
                   OR m.descripcion ILIKE ?
                   OR CAST(m.id_mantenimiento AS varchar) = ?)
              AND (CAST(? AS integer) IS NULL OR m.cod_estado_mantenimiento = CAST(? AS integer))
              AND (CAST(? AS integer) IS NULL OR m.cod_tipo_mantenimiento   = CAST(? AS integer))
              AND (CAST(? AS date)    IS NULL OR m.fecha                    = CAST(? AS date))
            """;

    private static final RowMapper<MantenimientoResponse> FILA = (rs, n) -> {
        Date fecha = rs.getDate("fecha");
        return new MantenimientoResponse(
                rs.getInt("id_mantenimiento"),
                fecha == null ? null : fecha.toLocalDate().toString(),
                rs.getInt("cod_tipo_mantenimiento"),
                rs.getString("tipo_mantenimiento"),
                rs.getInt("cod_estado_mantenimiento"),
                rs.getString("estado_mantenimiento"),
                rs.getInt("id_elemento"),
                rs.getString("elemento"),
                rs.getString("serial"),
                rs.getString("descripcion"),
                rs.getString("observaciones"),
                rs.getString("documento"),
                rs.getString("tecnico"));
    };

    private final JdbcTemplate jdbc;

    public MantenimientoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long contar(String busqueda, Integer estado, Integer tipo, LocalDate fecha) {
        return jdbc.queryForObject("SELECT count(*) " + DESDE, Long.class,
                filtros(busqueda, estado, tipo, fecha));
    }

    public List<MantenimientoResponse> listar(String busqueda, Integer estado, Integer tipo, LocalDate fecha,
            int limite, int desplazamiento) {

        Object[] argumentos = filtros(busqueda, estado, tipo, fecha);
        Object[] conPagina = new Object[argumentos.length + 2];
        System.arraycopy(argumentos, 0, conPagina, 0, argumentos.length);
        conPagina[argumentos.length] = limite;
        conPagina[argumentos.length + 1] = desplazamiento;

        return jdbc.query(COLUMNAS + DESDE + """
                ORDER BY m.fecha DESC, m.id_mantenimiento DESC
                LIMIT ? OFFSET ?
                """, FILA, conPagina);
    }

    /** Un reporte concreto, con el tipo y el estado ya resueltos a texto. */
    public MantenimientoResponse buscar(Integer id) {
        List<MantenimientoResponse> encontrados = jdbc.query(COLUMNAS + """
                FROM mantenimiento m
                JOIN tipo_mantenimiento   tm ON tm.cod_tipo_mantenimiento   = m.cod_tipo_mantenimiento
                JOIN estado_mantenimiento em ON em.cod_estado_mantenimiento = m.cod_estado_mantenimiento
                JOIN usuario               u ON u.documento                 = m.documento
                WHERE m.id_mantenimiento = ?
                """, FILA, id);

        return encontrados.isEmpty() ? null : encontrados.get(0);
    }

    public boolean existeEstado(Integer codEstado) {
        Long cuantos = jdbc.queryForObject(
                "SELECT count(*) FROM estado_mantenimiento WHERE cod_estado_mantenimiento = ?",
                Long.class, codEstado);
        return cuantos != null && cuantos > 0;
    }

    public int cerrar(Integer id, String observaciones, Integer codEstado) {
        return jdbc.update("""
                UPDATE mantenimiento
                   SET observaciones = ?, cod_estado_mantenimiento = ?
                 WHERE id_mantenimiento = ?
                """, observaciones, codEstado, id);
    }

    public OpcionesMantenimientoResponse opciones() {
        List<OpcionesMantenimientoResponse.Tipo> tipos = jdbc.query(
                "SELECT cod_tipo_mantenimiento, tipo FROM tipo_mantenimiento ORDER BY cod_tipo_mantenimiento",
                (rs, n) -> new OpcionesMantenimientoResponse.Tipo(
                        rs.getInt("cod_tipo_mantenimiento"), rs.getString("tipo")));

        List<OpcionesMantenimientoResponse.Estado> estados = jdbc.query(
                "SELECT cod_estado_mantenimiento, estado FROM estado_mantenimiento ORDER BY cod_estado_mantenimiento",
                (rs, n) -> new OpcionesMantenimientoResponse.Estado(
                        rs.getInt("cod_estado_mantenimiento"), rs.getString("estado")));

        return new OpcionesMantenimientoResponse(tipos, estados);
    }

    private Object[] filtros(String busqueda, Integer estado, Integer tipo, LocalDate fecha) {
        String patron = busqueda == null ? null : "%" + busqueda + "%";
        Date fechaSql = fecha == null ? null : Date.valueOf(fecha);

        return new Object[] {
                busqueda, patron, patron, patron, busqueda,
                estado, estado,
                tipo, tipo,
                fechaSql, fechaSql
        };
    }
}
