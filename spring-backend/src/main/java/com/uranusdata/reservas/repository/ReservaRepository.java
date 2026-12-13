package com.uranusdata.reservas.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Acceso a reservas, detalles y catálogo reservable. La condición «sigue
 * ocupado» está en {@link #OCUPADO} porque se repite en cuatro consultas.
 */
@Repository
public class ReservaRepository {

    /** Reserva que todavía retiene lo que pidió. Se usa dentro de un NOT EXISTS. */
    private static final String OCUPADO = """
            (r.num_estado = 1 OR (r.num_estado = 2 AND r.plazo >= CURRENT_DATE))
            AND (p.id_reserva IS NULL OR p.cod_estado_prestamo = 1)""";

    private final JdbcTemplate jdbc;

    public ReservaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------- Catálogo ----------

    public List<Map<String, Object>> tiposDeElemento() {
        return jdbc.queryForList("SELECT cod_tipo_elemento, tipo FROM tipo_elemento ORDER BY tipo");
    }

    public List<Map<String, Object>> equiposDisponibles(Integer tipoId, String busqueda) {
        return jdbc.queryForList("""
                SELECT i.id_elemento, i.cod_elemento, i.nombre_elemento, i.modelo, i.descripcion,
                       t.tipo AS tipo_nombre, u.ubicacion AS ubicacion_nombre
                FROM inventario i JOIN tipo_elemento t USING(cod_tipo_elemento)
                JOIN ubi_elemento u USING(cod_ubi_elemento)
                WHERE i.cod_estado_elemento = 1 AND i.id_elemento_padre IS NULL
                  AND (CAST(? AS INTEGER) IS NULL OR i.cod_tipo_elemento = ?)
                  AND (CAST(? AS TEXT) IS NULL
                       OR concat_ws(' ', i.nombre_elemento, i.cod_elemento, i.modelo) ILIKE '%' || ? || '%')
                  AND NOT EXISTS (SELECT 1 FROM reserva_detalles d JOIN reserva r USING(id_reserva)
                        LEFT JOIN prestamo p USING(id_reserva)
                        WHERE d.id_elemento = i.id_elemento AND """ + OCUPADO + """
                        )
                ORDER BY i.nombre_elemento
                """, tipoId, tipoId, busqueda, busqueda);
    }

    public List<Map<String, Object>> accesoriosDisponibles(Integer tipoId, String busqueda) {
        return jdbc.queryForList("""
                SELECT s.id_stock, s.id_accesorio,
                       greatest(0, s.cantidad_disponible - COALESCE((
                           SELECT sum(d.cantidad_solicitada - d.cantidad_entregada)
                           FROM reserva_detalles d JOIN reserva r USING(id_reserva)
                           LEFT JOIN prestamo p USING(id_reserva)
                           WHERE d.id_stock = s.id_stock AND """ + OCUPADO + """
                           ), 0)) cantidad_disponible,
                       a.nombre AS nombre_accesorio, a.modelo AS modelo_accesorio, t.tipo AS tipo_nombre,
                       u.ubicacion AS ubicacion_nombre
                FROM stock_accesorios s JOIN inventario_accesorios a USING(id_accesorio)
                LEFT JOIN tipo_elemento t USING(cod_tipo_elemento)
                JOIN ubi_elemento u USING(cod_ubi_elemento)
                WHERE s.cantidad_disponible > 0
                  AND (CAST(? AS INTEGER) IS NULL OR a.cod_tipo_elemento = ?)
                  AND (CAST(? AS TEXT) IS NULL OR concat_ws(' ', a.nombre, a.modelo) ILIKE '%' || ? || '%')
                ORDER BY a.nombre, u.ubicacion
                """, tipoId, tipoId, busqueda, busqueda);
    }

    // ---------- Reservas ----------

    public List<Map<String, Object>> reservasDe(String documento) {
        return jdbc.queryForList("""
                SELECT r.id_reserva AS "id_Reserva", r.num_estado AS "Num_estado", r.documento, r.fecha, r.plazo,
                       er.estado AS estado_nombre, NULL AS docente_nombre, NULL AS docente_apellido,
                       CASE WHEN p.id_reserva IS NOT NULL THEN 'en_prestamo'
                            WHEN r.num_estado = 3 THEN 'rechazada'
                            WHEN r.num_estado = 2 AND r.plazo < CURRENT_DATE THEN 'no_recogida'
                            WHEN r.num_estado = 2 THEN 'aprobada' ELSE 'activa' END estado_calculado
                FROM reserva r JOIN estado_reserva er USING(num_estado)
                LEFT JOIN prestamo p USING(id_reserva)
                WHERE r.documento = ? ORDER BY r.fecha DESC, r.id_reserva DESC
                """, documento);
    }

    public List<Map<String, Object>> todasLasReservas(Integer estado) {
        return jdbc.queryForList("""
                SELECT r.id_reserva AS "id_Reserva", r.num_estado AS "Num_estado", r.documento, r.fecha, r.plazo,
                       er.estado AS estado_nombre, u.nombre AS docente_nombre, u.apellido AS docente_apellido,
                       CASE WHEN p.id_reserva IS NOT NULL THEN 'en_prestamo'
                            WHEN r.num_estado = 3 THEN 'rechazada'
                            WHEN r.num_estado = 2 AND r.plazo < CURRENT_DATE THEN 'no_recogida'
                            WHEN r.num_estado = 2 THEN 'aprobada' ELSE 'activa' END estado_calculado
                FROM reserva r JOIN estado_reserva er USING(num_estado) JOIN usuario u USING(documento)
                LEFT JOIN prestamo p USING(id_reserva)
                WHERE (CAST(? AS INTEGER) IS NULL OR r.num_estado = ?)
                ORDER BY r.fecha DESC, r.id_reserva DESC
                """, estado, estado);
    }

    public List<Map<String, Object>> detallesDe(Integer idReserva) {
        return jdbc.queryForList("""
                SELECT d.id_detalle, d.id_elemento, d.id_stock, d.cantidad_solicitada,
                       d.cantidad_entregada, d.cantidad_devuelta,
                       i.nombre_elemento, a.nombre AS nombre_accesorio
                FROM reserva_detalles d LEFT JOIN inventario i USING(id_elemento)
                LEFT JOIN stock_accesorios s USING(id_stock)
                LEFT JOIN inventario_accesorios a USING(id_accesorio)
                WHERE d.id_reserva = ? ORDER BY d.id_detalle
                """, idReserva);
    }

    public Integer crearReserva(String documento, LocalDate fecha, LocalDate plazo) {
        return jdbc.queryForObject("""
                INSERT INTO reserva(num_estado, documento, fecha, plazo)
                VALUES(1, ?, ?, ?) RETURNING id_reserva""", Integer.class, documento, fecha, plazo);
    }

    /** Solo devuelve la reserva si es de esa persona y sigue pendiente. */
    public List<Map<String, Object>> buscarPropiaPendiente(Integer id, String documento) {
        return jdbc.queryForList(
                "SELECT fecha, plazo FROM reserva WHERE id_reserva = ? AND documento = ? AND num_estado = 1",
                id, documento);
    }

    public void actualizarFechas(Integer id, LocalDate fecha, LocalDate plazo) {
        jdbc.update("UPDATE reserva SET fecha = ?, plazo = ? WHERE id_reserva = ?", fecha, plazo, id);
    }

    public void borrarDetalles(Integer idReserva) {
        jdbc.update("DELETE FROM reserva_detalles WHERE id_reserva = ?", idReserva);
    }

    public void borrarReserva(Integer id) {
        jdbc.update("DELETE FROM reserva WHERE id_reserva = ?", id);
    }

    /** Solo cambia de estado si sigue pendiente: así dos revisores no chocan. */
    public int decidirSiSiguePendiente(Integer id, Integer nuevoEstado) {
        return jdbc.update("UPDATE reserva SET num_estado = ? WHERE id_reserva = ? AND num_estado = 1",
                nuevoEstado, id);
    }

    // ---------- Detalles, con bloqueo ----------

    /** Bloquea el equipo si sigue libre; null si ya lo tomaron. */
    public Integer bloquearEquipoDisponible(Integer idElemento) {
        return jdbc.query("""
                SELECT id_elemento FROM inventario i
                WHERE id_elemento = ? AND cod_estado_elemento = 1 AND id_elemento_padre IS NULL
                  AND NOT EXISTS(SELECT 1 FROM reserva_detalles x JOIN reserva r USING(id_reserva)
                        LEFT JOIN prestamo p USING(id_reserva)
                        WHERE x.id_elemento = i.id_elemento AND """ + OCUPADO + """
                        )
                FOR UPDATE""", rs -> rs.next() ? rs.getInt(1) : null, idElemento);
    }

    /** Bloquea el stock si quedan al menos esas unidades libres; null si no. */
    public Integer bloquearStockConUnidades(Integer idStock, Integer cantidad) {
        return jdbc.query("""
                SELECT s.id_stock FROM stock_accesorios s
                WHERE id_stock = ?
                  AND greatest(0, s.cantidad_disponible - COALESCE((
                      SELECT sum(x.cantidad_solicitada - x.cantidad_entregada)
                      FROM reserva_detalles x JOIN reserva r USING(id_reserva)
                      LEFT JOIN prestamo p USING(id_reserva)
                      WHERE x.id_stock = s.id_stock AND """ + OCUPADO + """
                      ), 0)) >= ?
                FOR UPDATE""", rs -> rs.next() ? rs.getInt(1) : null, idStock, cantidad);
    }

    public void insertarDetalle(Integer idReserva, Integer idElemento, Integer idStock, Integer cantidad) {
        jdbc.update("""
                INSERT INTO reserva_detalles(id_reserva, id_elemento, id_stock, cantidad_solicitada)
                VALUES(?, ?, ?, ?)""", idReserva, idElemento, idStock, cantidad);
    }
}
