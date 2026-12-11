package com.uranusdata.reservas.service;

import com.uranusdata.reservas.api.MovimientoPrestamo;
import com.uranusdata.reservas.api.ReservaHistorialApi;
import com.uranusdata.reservas.dto.*;
import com.uranusdata.reservas.repository.ReservaRepository;
import com.uranusdata.shared.web.ApiException;
import java.sql.Date;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reglas de negocio y coordinación del módulo de reservas. */
@Service
public class ReservaService implements ReservaHistorialApi {
    private final ReservaRepository reservas;

    public ReservaService(ReservaRepository reservas) { this.reservas=reservas; }

    public List<Map<String,Object>> tiposElemento() { return reservas.tiposElemento(); }
    public List<Map<String,Object>> equiposDisponibles(String search,String tipo) {
        return reservas.equiposDisponibles(limpiar(search),parsearTipo(tipo));
    }
    public List<Map<String,Object>> accesoriosDisponibles(String search,String tipo) {
        return reservas.accesoriosDisponibles(limpiar(search),parsearTipo(tipo));
    }
    public List<Map<String,Object>> listarPropias(String documento) { return reservas.listarPropias(documento); }
    public List<Map<String,Object>> listarTodas(Integer estado) { return reservas.listarTodas(estado); }

    @Transactional
    public Map<String,Object> crear(String documento,CrearReservaRequest solicitud) {
        validar(solicitud);
        Integer id=reservas.crear(documento,solicitud.fecha(),solicitud.plazo());
        guardarDetalles(id,solicitud.detalles());
        return Map.of("success",true,"mensaje","Solicitud de reserva enviada al técnico.","data",Map.of("id_Reserva",id));
    }

    @Transactional
    public Map<String,Object> actualizar(Integer id,String documento,ActualizarReservaRequest solicitud) {
        if(solicitud==null || (solicitud.fecha()==null && solicitud.plazo()==null && solicitud.detalles()==null))
            throw error("Envía al menos un campo para actualizar.");
        Map<String,Object> actual=reservas.pendientePropia(id,documento);
        if(actual==null) throw new ApiException(HttpStatus.NOT_FOUND,"La reserva no existe o ya fue revisada.");
        LocalDate fecha=solicitud.fecha()==null?((Date)actual.get("fecha")).toLocalDate():solicitud.fecha();
        LocalDate plazo=solicitud.plazo()==null?(actual.get("plazo")==null?null:((Date)actual.get("plazo")).toLocalDate()):solicitud.plazo();
        if(plazo!=null && plazo.isBefore(fecha)) throw error("El plazo para recoger no puede ser anterior a la fecha de la reserva.");
        if(solicitud.detalles()!=null && solicitud.detalles().isEmpty()) throw error("La reserva debe tener al menos un elemento.");
        reservas.actualizar(id,fecha,plazo);
        if(solicitud.detalles()!=null) {
            reservas.borrarDetalles(id);
            guardarDetalles(id,solicitud.detalles());
        }
        return Map.of("success",true,"mensaje","Reserva actualizada.");
    }

    @Transactional
    public Map<String,Object> cancelar(Integer id,String documento) {
        if(reservas.pendientePropia(id,documento)==null)
            throw new ApiException(HttpStatus.NOT_FOUND,"La reserva no existe o ya fue revisada.");
        reservas.cancelar(id);
        return Map.of("success",true,"mensaje","Reserva cancelada.");
    }

    @Transactional
    public Map<String,Object> decidir(Integer id,Integer estado) {
        if(estado==null || !List.of(2,3).contains(estado)) throw error("La decisión debe ser aprobar (2) o rechazar (3).");
        if(!reservas.cambiarEstado(id,estado)) throw new ApiException(HttpStatus.CONFLICT,"La solicitud ya fue revisada o no existe.");
        return Map.of("success",true,"mensaje",estado==2?"Reserva aprobada.":"Reserva rechazada.");
    }

    @Override
    @Transactional(readOnly=true)
    public List<MovimientoPrestamo> movimientosPrestamoDelEquipo(Integer idElemento) {
        return reservas.movimientosPrestamoDelEquipo(idElemento);
    }

    private void validar(CrearReservaRequest solicitud) {
        if(solicitud==null || solicitud.fecha()==null || solicitud.plazo()==null || solicitud.detalles()==null || solicitud.detalles().isEmpty())
            throw error("Fecha, plazo y al menos un elemento son obligatorios.");
        if(solicitud.fecha().isBefore(LocalDate.now()) || solicitud.plazo().isBefore(solicitud.fecha()))
            throw error("La fecha debe ser hoy o posterior y el plazo no puede ser anterior.");
    }

    private void guardarDetalles(Integer id,List<DetalleReservaRequest> detalles) {
        Set<String> vistos=new HashSet<>();
        for(DetalleReservaRequest detalle:detalles) {
            if(detalle==null || (detalle.id_elemento()==null)==(detalle.id_stock()==null)
                    || detalle.cantidad()==null || detalle.cantidad()<1)
                throw error("Cada detalle debe indicar un solo elemento y una cantidad positiva.");
            String clave=detalle.id_elemento()!=null?"e"+detalle.id_elemento():"s"+detalle.id_stock();
            if(!vistos.add(clave)) throw error("No repitas el mismo elemento en la reserva.");
            if(detalle.id_elemento()!=null) {
                if(detalle.cantidad()!=1 || !reservas.bloquearEquipoDisponible(detalle.id_elemento()))
                    throw error("Uno de los equipos ya no está disponible.");
            } else if(!reservas.bloquearStockDisponible(detalle.id_stock(),detalle.cantidad())) {
                throw error("No hay suficientes unidades disponibles del accesorio seleccionado.");
            }
            reservas.agregarDetalle(id,detalle);
        }
    }

    private static String limpiar(String value) { return value==null||value.isBlank()?null:value.trim(); }
    private static Integer parsearTipo(String value) {
        if(value==null||value.isBlank()) return null;
        try { return Integer.valueOf(value); }
        catch(NumberFormatException ex) { throw error("El tipo de elemento no es válido."); }
    }
    private static ApiException error(String mensaje) { return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,mensaje); }
}
