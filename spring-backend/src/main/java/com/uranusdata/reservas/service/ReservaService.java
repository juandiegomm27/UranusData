package com.uranusdata.reservas.service;

import com.uranusdata.reservas.dto.ReservaRequests.Detalle;
import com.uranusdata.reservas.dto.ReservaRequests.Decision;
import com.uranusdata.reservas.dto.ReservaRequests.Solicitud;
import com.uranusdata.reservas.repository.ReservaRepository;
import com.uranusdata.shared.web.ApiException;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reglas de las reservas: el Docente solicita, el Técnico o el Gerente revisa.
 * Aquí se arma además la forma anidada que espera el frontend.
 */
@Service
public class ReservaService {

    private static final int APROBADA = 2;
    private static final int RECHAZADA = 3;

    private final ReservaRepository repositorio;

    public ReservaService(ReservaRepository repositorio) {
        this.repositorio = repositorio;
    }

    // ---------- Catálogo ----------

    @Transactional(readOnly = true)
    public List<Map<String, Object>> tipos() {
        return repositorio.tiposDeElemento();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> equiposDisponibles(String busqueda, String tipo) {
        Integer tipoId = aEntero(tipo);
        return anidarEquipos(repositorio.equiposDisponibles(tipoId, vacioANulo(busqueda)));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> accesoriosDisponibles(String busqueda, String tipo) {
        Integer tipoId = aEntero(tipo);
        List<Map<String, Object>> filas = repositorio.accesoriosDisponibles(tipoId, vacioANulo(busqueda));
        // La resta de lo ya reservado puede dejar el stock en cero: ese no se ofrece.
        filas.removeIf(fila -> ((Number) fila.get("cantidad_disponible")).intValue() < 1);
        return anidarAccesorios(filas);
    }

    // ---------- Reservas del Docente ----------

    @Transactional(readOnly = true)
    public List<Map<String, Object>> misReservas(String documento) {
        return conDetalles(repositorio.reservasDe(documento), false);
    }

    @Transactional
    public Integer crear(Solicitud solicitud, String documento) {
        validar(solicitud);
        Integer id = repositorio.crearReserva(documento, solicitud.fecha(), solicitud.plazo());
        guardarDetalles(id, solicitud.detalles());
        return id;
    }

    @Transactional
    public void actualizar(Integer id, Solicitud solicitud, String documento) {
        if (solicitud.fecha() == null && solicitud.plazo() == null && solicitud.detalles() == null) {
            throw invalida("Envía al menos un campo para actualizar.");
        }

        Map<String, Object> actual = exigirPropiaPendiente(id, documento);
        LocalDate fecha = solicitud.fecha() == null ? aFecha(actual.get("fecha")) : solicitud.fecha();
        LocalDate plazo = solicitud.plazo() == null ? aFecha(actual.get("plazo")) : solicitud.plazo();

        if (plazo != null && plazo.isBefore(fecha)) {
            throw invalida("El plazo para recoger no puede ser anterior a la fecha de la reserva.");
        }
        repositorio.actualizarFechas(id, fecha, plazo);

        if (solicitud.detalles() != null) {
            if (solicitud.detalles().isEmpty()) {
                throw invalida("La reserva debe tener al menos un elemento.");
            }
            repositorio.borrarDetalles(id);
            guardarDetalles(id, solicitud.detalles());
        }
    }

    @Transactional
    public void cancelar(Integer id, String documento) {
        exigirPropiaPendiente(id, documento);
        repositorio.borrarReserva(id);
    }

    // ---------- Revisión ----------

    @Transactional(readOnly = true)
    public List<Map<String, Object>> todas(Integer estado) {
        return conDetalles(repositorio.todasLasReservas(estado), true);
    }

    /** @return el mensaje para el usuario. */
    @Transactional
    public String decidir(Integer id, Decision decision) {
        Integer nuevoEstado = decision.num_estado();
        if (nuevoEstado == null || !List.of(APROBADA, RECHAZADA).contains(nuevoEstado)) {
            throw invalida("La decisión debe ser aprobar (2) o rechazar (3).");
        }
        if (repositorio.decidirSiSiguePendiente(id, nuevoEstado) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "La solicitud ya fue revisada o no existe.");
        }
        return nuevoEstado == APROBADA ? "Reserva aprobada." : "Reserva rechazada.";
    }

    // ---------- Reglas ----------

    private static void validar(Solicitud s) {
        if (s == null || s.fecha() == null || s.plazo() == null
                || s.detalles() == null || s.detalles().isEmpty()) {
            throw invalida("Fecha, plazo y al menos un elemento son obligatorios.");
        }
        if (s.fecha().isBefore(LocalDate.now()) || s.plazo().isBefore(s.fecha())) {
            throw invalida("La fecha debe ser hoy o posterior y el plazo no puede ser anterior.");
        }
    }

    private Map<String, Object> exigirPropiaPendiente(Integer id, String documento) {
        List<Map<String, Object>> filas = repositorio.buscarPropiaPendiente(id, documento);
        if (filas.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "La reserva no existe o ya fue revisada.");
        }
        return filas.get(0);
    }

    /**
     * Guarda cada línea comprobando que siga disponible. El bloqueo de la fila
     * evita que dos personas reserven el mismo equipo a la vez.
     */
    private void guardarDetalles(Integer idReserva, List<Detalle> detalles) {
        Set<String> vistos = new HashSet<>();
        for (Detalle d : detalles) {
            exigirLineaCoherente(d);

            String clave = d.id_elemento() != null ? "e" + d.id_elemento() : "s" + d.id_stock();
            if (!vistos.add(clave)) {
                throw invalida("No repitas el mismo elemento en la reserva.");
            }

            if (d.id_elemento() != null) {
                if (repositorio.bloquearEquipoDisponible(d.id_elemento()) == null || d.cantidad() != 1) {
                    throw invalida("Uno de los equipos ya no está disponible.");
                }
            } else if (repositorio.bloquearStockConUnidades(d.id_stock(), d.cantidad()) == null) {
                throw invalida("No hay suficientes unidades disponibles del accesorio seleccionado.");
            }

            repositorio.insertarDetalle(idReserva, d.id_elemento(), d.id_stock(), d.cantidad());
        }
    }

    /** Una línea trae equipo o accesorio, nunca los dos ni ninguno. */
    private static void exigirLineaCoherente(Detalle d) {
        boolean unoSolo = d != null && (d.id_elemento() == null) != (d.id_stock() == null);
        if (!unoSolo || d.cantidad() == null || d.cantidad() < 1) {
            throw invalida("Cada detalle debe indicar un solo elemento y una cantidad positiva.");
        }
    }

    // ---------- Forma de la respuesta ----------

    private static List<Map<String, Object>> anidarEquipos(List<Map<String, Object>> filas) {
        for (Map<String, Object> fila : filas) {
            Object tipo = fila.remove("tipo_nombre");
            Object ubicacion = fila.remove("ubicacion_nombre");
            fila.put("tipo", objeto("tipo", tipo));
            fila.put("ubicacion", objeto("ubicacion", ubicacion));
        }
        return filas;
    }

    private static List<Map<String, Object>> anidarAccesorios(List<Map<String, Object>> filas) {
        for (Map<String, Object> fila : filas) {
            Object nombre = fila.remove("nombre_accesorio");
            Object modelo = fila.remove("modelo_accesorio");
            Object tipo = fila.remove("tipo_nombre");
            Object ubicacion = fila.remove("ubicacion_nombre");
            fila.put("accesorio", objeto("nombre", nombre, "modelo", modelo, "tipo", tipo));
            fila.put("ubicacion", objeto("ubicacion", ubicacion));
        }
        return filas;
    }

    private List<Map<String, Object>> conDetalles(List<Map<String, Object>> filas, boolean incluirDocente) {
        for (Map<String, Object> fila : filas) {
            Integer id = ((Number) fila.get("id_Reserva")).intValue();

            fila.put("estado", objeto("Num_estado", fila.get("Num_estado"), "estado", fila.get("estado_nombre")));
            fila.remove("estado_nombre");

            if (incluirDocente) {
                fila.put("docente", objeto("nombre", fila.get("docente_nombre"),
                        "apellido", fila.get("docente_apellido")));
            }
            fila.remove("docente_nombre");
            fila.remove("docente_apellido");

            List<Map<String, Object>> detalles = repositorio.detallesDe(id);
            for (Map<String, Object> detalle : detalles) {
                Object nombreEquipo = detalle.remove("nombre_elemento");
                Object nombreAccesorio = detalle.remove("nombre_accesorio");
                if (detalle.get("id_elemento") != null) {
                    detalle.put("elemento", objeto("nombre_elemento", nombreEquipo));
                }
                if (detalle.get("id_stock") != null) {
                    detalle.put("stock", objeto("accesorio", objeto("nombre", nombreAccesorio)));
                }
            }
            fila.put("detalles", detalles);
        }
        return filas;
    }

    // ----------

    private static Integer aEntero(String texto) {
        try {
            return texto == null || texto.isBlank() ? null : Integer.valueOf(texto);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String vacioANulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    private static LocalDate aFecha(Object valor) {
        return valor == null ? null : ((java.sql.Date) valor).toLocalDate();
    }

    private static ApiException invalida(String mensaje) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, mensaje);
    }

    /**
     * LinkedHashMap y no Map.of porque estos objetos llevan valores nulos:
     * un accesorio sin tipo, o una reserva sin docente.
     */
    private static Map<String, Object> objeto(Object... pares) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put((String) pares[i], pares[i + 1]);
        }
        return mapa;
    }
}
