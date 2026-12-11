package com.uranusdata.reservas.repository;

import com.uranusdata.reservas.api.MovimientoPrestamo;
import com.uranusdata.reservas.dto.DetalleReservaRequest;
import java.sql.Timestamp;
import java.time.ZoneOffset;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Acceso SQL del módulo de reservas y préstamos. */
@Repository
public class ReservaRepository {
    private final JdbcTemplate jdbc;

    public ReservaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Map<String,Object>> tiposElemento() {
        return jdbc.queryForList("SELECT cod_tipo_elemento, tipo FROM tipo_elemento ORDER BY tipo");
    }

    public List<Map<String,Object>> equiposDisponibles(String search, Integer tipo) {
        List<Map<String,Object>> rows=jdbc.queryForList("""
            SELECT i.id_elemento,i.cod_elemento,i.nombre_elemento,i.modelo,i.descripcion,
                   t.tipo AS tipo_nombre,u.ubicacion AS ubicacion_nombre
            FROM inventario i JOIN tipo_elemento t USING(cod_tipo_elemento)
            JOIN ubi_elemento u USING(cod_ubi_elemento)
            WHERE i.cod_estado_elemento=1 AND i.id_elemento_padre IS NULL
              AND (CAST(? AS INTEGER) IS NULL OR i.cod_tipo_elemento=?)
              AND (CAST(? AS TEXT) IS NULL OR concat_ws(' ',i.nombre_elemento,i.cod_elemento,i.modelo) ILIKE '%'||?||'%')
              AND NOT EXISTS (SELECT 1 FROM reserva_detalles d JOIN reserva r USING(id_reserva)
                    LEFT JOIN prestamo p USING(id_reserva) WHERE d.id_elemento=i.id_elemento
                    AND (r.num_estado=1 OR (r.num_estado=2 AND r.plazo>=CURRENT_DATE))
                    AND (p.id_reserva IS NULL OR p.cod_estado_prestamo=1))
            ORDER BY i.nombre_elemento
            """,tipo,tipo,search,search);
        rows.forEach(row -> {
            row.put("tipo", objeto("tipo",row.remove("tipo_nombre")));
            row.put("ubicacion", objeto("ubicacion",row.remove("ubicacion_nombre")));
        });
        return rows;
    }

    public List<Map<String,Object>> accesoriosDisponibles(String search, Integer tipo) {
        List<Map<String,Object>> rows=jdbc.queryForList("""
            SELECT s.id_stock,s.id_accesorio,
                   greatest(0,s.cantidad_disponible-COALESCE((SELECT sum(d.cantidad_solicitada-d.cantidad_entregada)
                     FROM reserva_detalles d JOIN reserva r USING(id_reserva) LEFT JOIN prestamo p USING(id_reserva)
                     WHERE d.id_stock=s.id_stock AND (r.num_estado=1 OR (r.num_estado=2 AND r.plazo>=CURRENT_DATE))
                       AND (p.id_reserva IS NULL OR p.cod_estado_prestamo=1)),0)) cantidad_disponible,
                   a.nombre AS nombre_accesorio,a.modelo AS modelo_accesorio,t.tipo AS tipo_nombre,
                   u.ubicacion AS ubicacion_nombre
            FROM stock_accesorios s JOIN inventario_accesorios a USING(id_accesorio)
            LEFT JOIN tipo_elemento t USING(cod_tipo_elemento) JOIN ubi_elemento u USING(cod_ubi_elemento)
            WHERE s.cantidad_disponible>0 AND (CAST(? AS INTEGER) IS NULL OR a.cod_tipo_elemento=?)
              AND (CAST(? AS TEXT) IS NULL OR concat_ws(' ',a.nombre,a.modelo) ILIKE '%'||?||'%')
            ORDER BY a.nombre,u.ubicacion
            """,tipo,tipo,search,search);
        rows.removeIf(row -> ((Number)row.get("cantidad_disponible")).intValue()<1);
        rows.forEach(row -> {
            row.put("accesorio",objeto("nombre",row.remove("nombre_accesorio"),"modelo",row.remove("modelo_accesorio"),"tipo",row.remove("tipo_nombre")));
            row.put("ubicacion",objeto("ubicacion",row.remove("ubicacion_nombre")));
        });
        return rows;
    }

    public List<Map<String,Object>> listarPropias(String documento) {
        return completarDetalles(jdbc.queryForList("""
            SELECT r.id_reserva AS "id_Reserva",r.num_estado AS "Num_estado",r.documento,r.fecha,r.plazo,
                   er.estado AS estado_nombre,NULL AS docente_nombre,NULL AS docente_apellido,
                   CASE WHEN p.id_reserva IS NOT NULL THEN 'en_prestamo' WHEN r.num_estado=3 THEN 'rechazada'
                        WHEN r.num_estado=2 AND r.plazo<CURRENT_DATE THEN 'no_recogida'
                        WHEN r.num_estado=2 THEN 'aprobada' ELSE 'activa' END estado_calculado
            FROM reserva r JOIN estado_reserva er USING(num_estado) LEFT JOIN prestamo p USING(id_reserva)
            WHERE r.documento=? ORDER BY r.fecha DESC,r.id_reserva DESC
            """,documento),false);
    }

    public List<Map<String,Object>> listarTodas(Integer estado) {
        return completarDetalles(jdbc.queryForList("""
            SELECT r.id_reserva AS "id_Reserva",r.num_estado AS "Num_estado",r.documento,r.fecha,r.plazo,
                   er.estado AS estado_nombre,u.nombre AS docente_nombre,u.apellido AS docente_apellido,
                   CASE WHEN p.id_reserva IS NOT NULL THEN 'en_prestamo' WHEN r.num_estado=3 THEN 'rechazada'
                        WHEN r.num_estado=2 AND r.plazo<CURRENT_DATE THEN 'no_recogida'
                        WHEN r.num_estado=2 THEN 'aprobada' ELSE 'activa' END estado_calculado
            FROM reserva r JOIN estado_reserva er USING(num_estado) JOIN usuario u USING(documento)
            LEFT JOIN prestamo p USING(id_reserva)
            WHERE (CAST(? AS INTEGER) IS NULL OR r.num_estado=?) ORDER BY r.fecha DESC,r.id_reserva DESC
            """,estado,estado),true);
    }

    public Map<String,Object> pendientePropia(Integer id,String documento) {
        List<Map<String,Object>> rows=jdbc.queryForList(
                "SELECT fecha,plazo FROM reserva WHERE id_reserva=? AND documento=? AND num_estado=1",id,documento);
        return rows.isEmpty()?null:rows.get(0);
    }

    public Integer crear(String documento,java.time.LocalDate fecha,java.time.LocalDate plazo) {
        return jdbc.queryForObject("INSERT INTO reserva(num_estado,documento,fecha,plazo) VALUES(1,?,?,?) RETURNING id_reserva",
                Integer.class,documento,fecha,plazo);
    }
    public void actualizar(Integer id,java.time.LocalDate fecha,java.time.LocalDate plazo) {
        jdbc.update("UPDATE reserva SET fecha=?,plazo=? WHERE id_reserva=?",fecha,plazo,id);
    }
    public void borrarDetalles(Integer id) { jdbc.update("DELETE FROM reserva_detalles WHERE id_reserva=?",id); }
    public void cancelar(Integer id) { jdbc.update("DELETE FROM reserva WHERE id_reserva=?",id); }

    public boolean bloquearEquipoDisponible(Integer id) {
        Integer encontrado=jdbc.query("""
            SELECT id_elemento FROM inventario i WHERE id_elemento=? AND cod_estado_elemento=1
              AND id_elemento_padre IS NULL AND NOT EXISTS(
                SELECT 1 FROM reserva_detalles d JOIN reserva r USING(id_reserva) LEFT JOIN prestamo p USING(id_reserva)
                WHERE d.id_elemento=i.id_elemento AND (r.num_estado=1 OR (r.num_estado=2 AND r.plazo>=CURRENT_DATE))
                  AND (p.id_reserva IS NULL OR p.cod_estado_prestamo=1)) FOR UPDATE
            """,rs -> rs.next()?rs.getInt(1):null,id);
        return encontrado!=null;
    }
    public boolean bloquearStockDisponible(Integer id,Integer cantidad) {
        Integer encontrado=jdbc.query("""
            SELECT s.id_stock FROM stock_accesorios s WHERE id_stock=? AND greatest(0,s.cantidad_disponible-COALESCE(
              (SELECT sum(d.cantidad_solicitada-d.cantidad_entregada) FROM reserva_detalles d
               JOIN reserva r USING(id_reserva) LEFT JOIN prestamo p USING(id_reserva)
               WHERE d.id_stock=s.id_stock AND (r.num_estado=1 OR (r.num_estado=2 AND r.plazo>=CURRENT_DATE))
                 AND (p.id_reserva IS NULL OR p.cod_estado_prestamo=1)),0))>=? FOR UPDATE
            """,rs -> rs.next()?rs.getInt(1):null,id,cantidad);
        return encontrado!=null;
    }
    public void agregarDetalle(Integer id,DetalleReservaRequest detalle) {
        jdbc.update("INSERT INTO reserva_detalles(id_reserva,id_elemento,id_stock,cantidad_solicitada) VALUES(?,?,?,?)",
                id,detalle.id_elemento(),detalle.id_stock(),detalle.cantidad());
    }
    public boolean cambiarEstado(Integer id,Integer estado) {
        return jdbc.update("UPDATE reserva SET num_estado=? WHERE id_reserva=? AND num_estado=1",estado,id)>0;
    }

    public List<MovimientoPrestamo> movimientosPrestamoDelEquipo(Integer idElemento) {
        return jdbc.query("""
            SELECT -p.id_reserva AS id_movimiento,
                   CASE p.cod_estado_prestamo WHEN 1 THEN 'Préstamo solicitado'
                     WHEN 2 THEN 'Equipo entregado en préstamo' WHEN 3 THEN 'Equipo devuelto'
                     WHEN 4 THEN 'Equipo reportado como perdido' WHEN 5 THEN 'Equipo reportado como dañado'
                     ELSE 'Movimiento de préstamo' END || ' · reserva #' || p.id_reserva AS descripcion,
                   r.documento,concat_ws(' ',u.nombre,u.apellido) AS usuario,
                   COALESCE(p.fecha_inicio::timestamptz,r.fecha::timestamptz) AS fecha
            FROM reserva_detalles d JOIN reserva r USING(id_reserva) JOIN prestamo p USING(id_reserva)
            JOIN usuario u USING(documento) WHERE d.id_elemento=?
            """,(rs,n)-> {
                Timestamp fecha=rs.getTimestamp("fecha");
                return new MovimientoPrestamo(rs.getInt("id_movimiento"),"prestamo",rs.getString("descripcion"),
                        rs.getString("documento"),rs.getString("usuario"),
                        fecha==null?null:fecha.toInstant().atOffset(ZoneOffset.UTC));
            },idElemento);
    }

    private List<Map<String,Object>> completarDetalles(List<Map<String,Object>> reservas,boolean incluirDocente) {
        for(Map<String,Object> reserva:reservas) {
            Integer id=((Number)reserva.get("id_Reserva")).intValue();
            reserva.put("estado",objeto("Num_estado",reserva.get("Num_estado"),"estado",reserva.remove("estado_nombre")));
            if(incluirDocente) reserva.put("docente",objeto("nombre",reserva.remove("docente_nombre"),"apellido",reserva.remove("docente_apellido")));
            else { reserva.remove("docente_nombre"); reserva.remove("docente_apellido"); }
            List<Map<String,Object>> detalles=jdbc.queryForList("""
                SELECT d.id_detalle,d.id_elemento,d.id_stock,d.cantidad_solicitada,d.cantidad_entregada,d.cantidad_devuelta,
                       i.nombre_elemento,a.nombre AS nombre_accesorio
                FROM reserva_detalles d LEFT JOIN inventario i USING(id_elemento)
                LEFT JOIN stock_accesorios s USING(id_stock) LEFT JOIN inventario_accesorios a USING(id_accesorio)
                WHERE d.id_reserva=? ORDER BY d.id_detalle
                """,id);
            for(Map<String,Object> detalle:detalles) {
                Object equipo=detalle.remove("nombre_elemento"), accesorio=detalle.remove("nombre_accesorio");
                if(detalle.get("id_elemento")!=null) detalle.put("elemento",objeto("nombre_elemento",equipo));
                if(detalle.get("id_stock")!=null) detalle.put("stock",objeto("accesorio",objeto("nombre",accesorio)));
            }
            reserva.put("detalles",detalles);
        }
        return reservas;
    }
    private static Map<String,Object> objeto(Object... pares) {
        Map<String,Object> mapa=new LinkedHashMap<>();
        for(int i=0;i<pares.length;i+=2) mapa.put((String)pares[i],pares[i+1]);
        return mapa;
    }
}
