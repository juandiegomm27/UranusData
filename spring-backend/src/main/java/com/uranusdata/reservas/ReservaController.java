package com.uranusdata.reservas;

import com.uranusdata.shared.web.ApiException;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Flujo de solicitudes de reserva: docente solicita; técnico o gerente revisa. */
@RestController
public class ReservaController {
    private final JdbcTemplate jdbc;
    public ReservaController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record Detalle(Integer id_elemento, Integer id_stock, Integer cantidad) {}
    public record Solicitud(LocalDate fecha, LocalDate plazo, List<Detalle> detalles) {}
    public record Decision(Integer num_estado) {}

    @GetMapping("/catalogo/tipos-elemento")
    public Map<String,Object> tipos() {
        return Map.of("success", true, "data", jdbc.queryForList("SELECT cod_tipo_elemento, tipo FROM tipo_elemento ORDER BY tipo"));
    }

    @GetMapping("/catalogo/elementos-disponibles")
    public Map<String,Object> elementos(@RequestParam(required=false) String search, @RequestParam(required=false) String tipo) {
        Integer tipoId = parseTipo(tipo);
        List<Map<String,Object>> rows = jdbc.queryForList("""
            SELECT i.id_elemento, i.cod_elemento, i.nombre_elemento, i.modelo, i.descripcion,
                   t.tipo AS tipo_nombre, u.ubicacion AS ubicacion_nombre
            FROM inventario i JOIN tipo_elemento t USING(cod_tipo_elemento)
            JOIN ubi_elemento u USING(cod_ubi_elemento)
            WHERE i.cod_estado_elemento=1 AND i.id_elemento_padre IS NULL
              AND (CAST(? AS INTEGER) IS NULL OR i.cod_tipo_elemento=?)
              AND (CAST(? AS TEXT) IS NULL OR concat_ws(' ',i.nombre_elemento,i.cod_elemento,i.modelo) ILIKE '%'||?||'%')
              AND NOT EXISTS (SELECT 1 FROM reserva_detalles d JOIN reserva r USING(id_reserva)
                    LEFT JOIN prestamo p USING(id_reserva) WHERE d.id_elemento=i.id_elemento
                    AND (r.num_estado=1 OR (r.num_estado=2 AND r.plazo>=CURRENT_DATE)) AND (p.id_reserva IS NULL OR p.cod_estado_prestamo=1))
            ORDER BY i.nombre_elemento
            """, tipoId, tipoId, blankToNull(search), blankToNull(search));
        return Map.of("success",true,"data",anidarEquipos(rows));
    }

    @GetMapping("/catalogo/accesorios-disponibles")
    public Map<String,Object> accesorios(@RequestParam(required=false) String search, @RequestParam(required=false) String tipo) {
        Integer tipoId = parseTipo(tipo);
        List<Map<String,Object>> rows = jdbc.queryForList("""
            SELECT s.id_stock, s.id_accesorio,
                   greatest(0,s.cantidad_disponible-COALESCE((SELECT sum(d.cantidad_solicitada-d.cantidad_entregada)
                     FROM reserva_detalles d JOIN reserva r USING(id_reserva) LEFT JOIN prestamo p USING(id_reserva)
                     WHERE d.id_stock=s.id_stock AND (r.num_estado=1 OR (r.num_estado=2 AND r.plazo>=CURRENT_DATE)) AND (p.id_reserva IS NULL OR p.cod_estado_prestamo=1)),0)) cantidad_disponible,
                   a.nombre AS nombre_accesorio, a.modelo AS modelo_accesorio, t.tipo AS tipo_nombre,
                   u.ubicacion AS ubicacion_nombre
            FROM stock_accesorios s JOIN inventario_accesorios a USING(id_accesorio)
            LEFT JOIN tipo_elemento t USING(cod_tipo_elemento)
            JOIN ubi_elemento u USING(cod_ubi_elemento)
            WHERE s.cantidad_disponible>0 AND (CAST(? AS INTEGER) IS NULL OR a.cod_tipo_elemento=?)
              AND (CAST(? AS TEXT) IS NULL OR concat_ws(' ',a.nombre,a.modelo) ILIKE '%'||?||'%')
            ORDER BY a.nombre, u.ubicacion
            """,tipoId,tipoId,blankToNull(search),blankToNull(search));
        rows.removeIf(r -> ((Number)r.get("cantidad_disponible")).intValue() < 1);
        return Map.of("success",true,"data",anidarAccesorios(rows));
    }

    @GetMapping("/mis-reserva") @PreAuthorize("hasRole('Docente')")
    public Map<String,Object> misReservas(Authentication auth) { return Map.of("success",true,"data",listar(auth.getName())); }

    @PostMapping("/mis-reserva") @PreAuthorize("hasRole('Docente')") @Transactional
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> crear(@RequestBody Solicitud solicitud, Authentication auth) {
        validar(solicitud);
        Integer id = jdbc.queryForObject("INSERT INTO reserva(num_estado,documento,fecha,plazo) VALUES(1,?,?,?) RETURNING id_reserva",Integer.class,auth.getName(),solicitud.fecha(),solicitud.plazo());
        guardarDetalles(id, solicitud.detalles());
        return Map.of("success",true,"mensaje","Solicitud de reserva enviada al técnico.","data",Map.of("id_Reserva",id));
    }

    @PutMapping("/mis-reserva/{id}") @PreAuthorize("hasRole('Docente')") @Transactional
    public Map<String,Object> actualizar(@PathVariable Integer id,@RequestBody Solicitud solicitud,Authentication auth) {
        if (solicitud.fecha()==null && solicitud.plazo()==null && solicitud.detalles()==null) throw error("Envía al menos un campo para actualizar.");
        Map<String,Object> actual = propiaPendiente(id,auth.getName());
        LocalDate fecha = solicitud.fecha()==null ? ((java.sql.Date)actual.get("fecha")).toLocalDate() : solicitud.fecha();
        LocalDate plazo = solicitud.plazo()==null ? (actual.get("plazo")==null?null:((java.sql.Date)actual.get("plazo")).toLocalDate()) : solicitud.plazo();
        if (plazo!=null && plazo.isBefore(fecha)) throw error("El plazo para recoger no puede ser anterior a la fecha de la reserva.");
        jdbc.update("UPDATE reserva SET fecha=?,plazo=? WHERE id_reserva=?",fecha,plazo,id);
        if (solicitud.detalles()!=null) { if(solicitud.detalles().isEmpty()) throw error("La reserva debe tener al menos un elemento."); jdbc.update("DELETE FROM reserva_detalles WHERE id_reserva=?",id); guardarDetalles(id,solicitud.detalles()); }
        return Map.of("success",true,"mensaje","Reserva actualizada.");
    }

    @DeleteMapping("/mis-reserva/{id}") @PreAuthorize("hasRole('Docente')") @Transactional
    public Map<String,Object> cancelar(@PathVariable Integer id,Authentication auth) {
        propiaPendiente(id,auth.getName()); jdbc.update("DELETE FROM reserva WHERE id_reserva=?",id);
        return Map.of("success",true,"mensaje","Reserva cancelada.");
    }

    @GetMapping("/reservas") @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    public Map<String,Object> todas(@RequestParam(required=false) Integer estado) {
        List<Map<String,Object>> filas=jdbc.queryForList("""
          SELECT r.id_reserva AS "id_Reserva",r.num_estado AS "Num_estado",r.documento,r.fecha,r.plazo,
                 er.estado AS estado_nombre,u.nombre AS docente_nombre,u.apellido AS docente_apellido,
                 CASE WHEN p.id_reserva IS NOT NULL THEN 'en_prestamo' WHEN r.num_estado=3 THEN 'rechazada'
                      WHEN r.num_estado=2 AND r.plazo<CURRENT_DATE THEN 'no_recogida'
                      WHEN r.num_estado=2 THEN 'aprobada' ELSE 'activa' END estado_calculado
          FROM reserva r JOIN estado_reserva er USING(num_estado) JOIN usuario u USING(documento)
          LEFT JOIN prestamo p USING(id_reserva)
          WHERE (CAST(? AS INTEGER) IS NULL OR r.num_estado=?) ORDER BY r.fecha DESC,r.id_reserva DESC
          """,estado,estado);
        return Map.of("success",true,"data",conDetalles(filas,true));
    }

    @PatchMapping("/reservas/{id}/estado") @PreAuthorize("hasAnyRole('Tecnico','Gerente')") @Transactional
    public Map<String,Object> decidir(@PathVariable Integer id,@RequestBody Decision decision) {
        if(decision.num_estado()==null || !List.of(2,3).contains(decision.num_estado())) throw error("La decisión debe ser aprobar (2) o rechazar (3).");
        int updated=jdbc.update("UPDATE reserva SET num_estado=? WHERE id_reserva=? AND num_estado=1",decision.num_estado(),id);
        if(updated==0) throw new ApiException(HttpStatus.CONFLICT,"La solicitud ya fue revisada o no existe.");
        return Map.of("success",true,"mensaje",decision.num_estado()==2?"Reserva aprobada.":"Reserva rechazada.");
    }

    private List<Map<String,Object>> listar(String documento) {
        List<Map<String,Object>> filas=jdbc.queryForList("""
          SELECT r.id_reserva AS "id_Reserva",r.num_estado AS "Num_estado",r.documento,r.fecha,r.plazo,
                 er.estado AS estado_nombre,NULL AS docente_nombre,NULL AS docente_apellido,
                 CASE WHEN p.id_reserva IS NOT NULL THEN 'en_prestamo' WHEN r.num_estado=3 THEN 'rechazada'
                      WHEN r.num_estado=2 AND r.plazo<CURRENT_DATE THEN 'no_recogida'
                      WHEN r.num_estado=2 THEN 'aprobada' ELSE 'activa' END estado_calculado
          FROM reserva r JOIN estado_reserva er USING(num_estado) LEFT JOIN prestamo p USING(id_reserva)
          WHERE r.documento=? ORDER BY r.fecha DESC,r.id_reserva DESC
          """,documento);
        return conDetalles(filas,false);
    }
    private Map<String,Object> propiaPendiente(Integer id,String documento) {
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT fecha,plazo FROM reserva WHERE id_reserva=? AND documento=? AND num_estado=1",id,documento);
        if(rows.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND,"La reserva no existe o ya fue revisada."); return rows.get(0);
    }
    private void validar(Solicitud s) {
        if(s==null || s.fecha()==null || s.plazo()==null || s.detalles()==null || s.detalles().isEmpty()) throw error("Fecha, plazo y al menos un elemento son obligatorios.");
        if(s.fecha().isBefore(LocalDate.now()) || s.plazo().isBefore(s.fecha())) throw error("La fecha debe ser hoy o posterior y el plazo no puede ser anterior.");
    }
    private void guardarDetalles(Integer id,List<Detalle> detalles) {
        Set<String> vistos=new HashSet<>();
        for(Detalle d:detalles) {
            if(d==null || (d.id_elemento()==null)==(d.id_stock()==null) || d.cantidad()==null || d.cantidad()<1) throw error("Cada detalle debe indicar un solo elemento y una cantidad positiva.");
            String key=d.id_elemento()!=null?"e"+d.id_elemento():"s"+d.id_stock(); if(!vistos.add(key)) throw error("No repitas el mismo elemento en la reserva.");
            if(d.id_elemento()!=null) {
                Integer n=jdbc.query("SELECT id_elemento FROM inventario i WHERE id_elemento=? AND cod_estado_elemento=1 AND id_elemento_padre IS NULL AND NOT EXISTS(SELECT 1 FROM reserva_detalles x JOIN reserva r USING(id_reserva) LEFT JOIN prestamo p USING(id_reserva) WHERE x.id_elemento=i.id_elemento AND (r.num_estado=1 OR (r.num_estado=2 AND r.plazo>=CURRENT_DATE)) AND (p.id_reserva IS NULL OR p.cod_estado_prestamo=1)) FOR UPDATE",rs->rs.next()?rs.getInt(1):null,d.id_elemento());
                if(n==null || d.cantidad()!=1) throw error("Uno de los equipos ya no está disponible.");
            } else {
                Integer n=jdbc.query("SELECT s.id_stock FROM stock_accesorios s WHERE id_stock=? AND greatest(0,s.cantidad_disponible-COALESCE((SELECT sum(x.cantidad_solicitada-x.cantidad_entregada) FROM reserva_detalles x JOIN reserva r USING(id_reserva) LEFT JOIN prestamo p USING(id_reserva) WHERE x.id_stock=s.id_stock AND (r.num_estado=1 OR (r.num_estado=2 AND r.plazo>=CURRENT_DATE)) AND (p.id_reserva IS NULL OR p.cod_estado_prestamo=1)),0))>=? FOR UPDATE",rs->rs.next()?rs.getInt(1):null,d.id_stock(),d.cantidad());
                if(n==null) throw error("No hay suficientes unidades disponibles del accesorio seleccionado.");
            }
            jdbc.update("INSERT INTO reserva_detalles(id_reserva,id_elemento,id_stock,cantidad_solicitada) VALUES(?,?,?,?)",id,d.id_elemento(),d.id_stock(),d.cantidad());
        }
    }
    private static Integer parseTipo(String tipo) { try { return tipo==null||tipo.isBlank()?null:Integer.valueOf(tipo); } catch(NumberFormatException e){return null;} }
    private static String blankToNull(String s) { return s==null||s.isBlank()?null:s.trim(); }
    private static ApiException error(String msg) { return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,msg); }

    private List<Map<String,Object>> anidarEquipos(List<Map<String,Object>> filas) {
        for (Map<String,Object> fila : filas) {
            Object tipo=fila.remove("tipo_nombre"), ubicacion=fila.remove("ubicacion_nombre");
            fila.put("tipo",objeto("tipo",tipo)); fila.put("ubicacion",objeto("ubicacion",ubicacion));
        }
        return filas;
    }

    private List<Map<String,Object>> anidarAccesorios(List<Map<String,Object>> filas) {
        for (Map<String,Object> fila : filas) {
            Object nombre=fila.remove("nombre_accesorio"), modelo=fila.remove("modelo_accesorio");
            Object tipo=fila.remove("tipo_nombre"), ubicacion=fila.remove("ubicacion_nombre");
            fila.put("accesorio",objeto("nombre",nombre,"modelo",modelo,"tipo",tipo));
            fila.put("ubicacion",objeto("ubicacion",ubicacion));
        }
        return filas;
    }

    private List<Map<String,Object>> conDetalles(List<Map<String,Object>> filas, boolean incluirDocente) {
        for (Map<String,Object> fila : filas) {
            Integer id=((Number)fila.get("id_Reserva")).intValue();
            fila.put("estado",objeto("Num_estado",fila.get("Num_estado"),"estado",fila.get("estado_nombre")));
            fila.remove("estado_nombre");
            if (incluirDocente) fila.put("docente",objeto("nombre",fila.get("docente_nombre"),"apellido",fila.get("docente_apellido")));
            fila.remove("docente_nombre"); fila.remove("docente_apellido");
            List<Map<String,Object>> detalles=jdbc.queryForList("""
              SELECT d.id_detalle,d.id_elemento,d.id_stock,d.cantidad_solicitada,d.cantidad_entregada,d.cantidad_devuelta,
                     i.nombre_elemento,a.nombre AS nombre_accesorio
              FROM reserva_detalles d LEFT JOIN inventario i USING(id_elemento)
              LEFT JOIN stock_accesorios s USING(id_stock) LEFT JOIN inventario_accesorios a USING(id_accesorio)
              WHERE d.id_reserva=? ORDER BY d.id_detalle
              """,id);
            for (Map<String,Object> detalle : detalles) {
                Object nombreEquipo=detalle.remove("nombre_elemento"), nombreAccesorio=detalle.remove("nombre_accesorio");
                if (detalle.get("id_elemento")!=null) detalle.put("elemento",objeto("nombre_elemento",nombreEquipo));
                if (detalle.get("id_stock")!=null) detalle.put("stock",objeto("accesorio",objeto("nombre",nombreAccesorio)));
            }
            fila.put("detalles",detalles);
        }
        return filas;
    }

    private static Map<String,Object> objeto(Object... pares) {
        Map<String,Object> mapa=new LinkedHashMap<>();
        for(int i=0;i<pares.length;i+=2) mapa.put((String)pares[i],pares[i+1]);
        return mapa;
    }
}
