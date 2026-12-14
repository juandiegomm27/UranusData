package com.uranusdata.inventario.equipos.service;

import com.uranusdata.inventario.equipos.domain.Equipo;
import com.uranusdata.inventario.equipos.domain.EstadoElemento;
import com.uranusdata.inventario.equipos.domain.Marca;
import com.uranusdata.inventario.equipos.domain.TipoElemento;
import com.uranusdata.inventario.equipos.domain.UbiElemento;
import com.uranusdata.inventario.equipos.dto.CrearEquipoRequest;
import com.uranusdata.inventario.equipos.dto.EquipoResponse;
import com.uranusdata.inventario.equipos.repository.EquipoRepository;
import com.uranusdata.inventario.equipos.repository.EstadoElementoRepository;
import com.uranusdata.inventario.equipos.repository.MarcaRepository;
import com.uranusdata.inventario.equipos.repository.TipoElementoRepository;
import com.uranusdata.inventario.equipos.repository.UbiElementoRepository;
import com.uranusdata.shared.web.ApiException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lo que cambia los activos fijos. Usa {@link EquipoConsultaService} solo para
 * devolver el detalle después de crear o actualizar.
 */
@Service
public class EquipoService {

        private final EquipoRepository equipos;
        private final TipoElementoRepository tipos;
        private final MarcaRepository marcas;
        private final EstadoElementoRepository estados;
        private final UbiElementoRepository ubicaciones;
        private final JdbcTemplate jdbc;
        private final EquipoConsultaService consultas;

        public EquipoService(
                EquipoRepository equipos,
                TipoElementoRepository tipos,
                MarcaRepository marcas,
                EstadoElementoRepository estados,
                UbiElementoRepository ubicaciones,
                JdbcTemplate jdbc,
                EquipoConsultaService consultas) {

                this.equipos = equipos;
                this.tipos = tipos;
                this.marcas = marcas;
                this.estados = estados;
                this.ubicaciones = ubicaciones;
                this.jdbc = jdbc;
                this.consultas = consultas;
        }

        /** Crea un activo fijo y registra el alta en el historial de movimientos. */
        @Transactional
        public EquipoResponse crear(CrearEquipoRequest datos, String documento) {
                validarUnicos(datos.codElemento(), datos.serial(), null);
                TipoElemento tipo = tipos.findById(datos.codTipoElemento())
                        .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "El tipo seleccionado no existe"));

                UbiElemento ubicacion = ubicaciones.findById(datos.codUbiElemento())
                        .orElseThrow(
                                () -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "La ubicación seleccionada no existe"));

                Marca marca = datos.codMarca() == null ? null : marcas.findById(datos.codMarca())
                        .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "La marca seleccionada no existe"));

                Equipo padre = buscarPadreValido(datos.idElementoPadre(), null);
                EstadoElemento activo = estados.findById(Equipo.ACTIVO)
                        .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "No existe el estado Activo"));

                Equipo equipo = equipos.save(new Equipo(
                        datos.codElemento(), datos.nombreElemento(), datos.serial(), datos.modelo(), datos.descripcion(), tipo, marca, activo, ubicacion));

                if (padre != null) {
                        equipo.vincularA(padre);
                }
                if (equipo.getCodElemento() == null || equipo.getCodElemento().isBlank()) {
                        equipo.cambiarDatos(
                                generarCodigo(equipo), 
                                equipo.getNombreElemento(), 
                                equipo.getSerial(),
                                equipo.getModelo(), 
                                equipo.getDescripcion()
                        );
                        equipo = equipos.save(equipo);
                }
                registrarMovimiento(equipo.getIdElemento(), "alta", "Equipo creado", documento, null);
                return consultas.detallePorId(equipo.getIdElemento());
        }

        /** Actualiza datos del activo, sin permitir cambios directos de estado. */
        @Transactional
        public EquipoResponse actualizar(Integer id, CrearEquipoRequest datos, String documento) {
                Equipo equipo = equipos.findById(id)
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Equipo no encontrado"));
                validarUnicos(datos.codElemento(), datos.serial(), id);

                TipoElemento tipo = tipos.findById(datos.codTipoElemento())
                        .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "El tipo seleccionado no existe"));

                UbiElemento ubicacion = ubicaciones.findById(datos.codUbiElemento())
                        .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "La ubicación seleccionada no existe"));

                Marca marca = datos.codMarca() == null ? null : marcas.findById(datos.codMarca())
                        .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "La marca seleccionada no existe"));

                Equipo padre = buscarPadreValido(datos.idElementoPadre(), equipo);

                String codigo = datos.codElemento();
                if ((codigo == null || codigo.isBlank()) && equipo.getCodElemento() != null) {
                        codigo = equipo.getCodElemento();
                }
                equipo.cambiarDatos(
                        codigo, 
                        datos.nombreElemento(), 
                        datos.serial(), 
                        datos.modelo(),
                        datos.descripcion()
                );

                equipo.cambiarClasificacion(
                        tipo, 
                        marca, 
                        equipo.getEstado(), 
                        ubicacion, 
                        padre
                );

                equipo = equipos.save(equipo);
                registrarMovimiento(equipo.getIdElemento(), "edicion", "Datos del equipo actualizados", documento, null);

                return consultas.detallePorId(equipo.getIdElemento());
        }

        /** Registra la baja lógica del activo y conserva su instantánea restaurable. */
        @Transactional
        public void darDeBaja(Integer id, String motivo, String documento) {
                Equipo equipo = equipos.findById(id)
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Activo no encontrado."));
                int estado = equipo.getEstado().getCodEstadoElemento();
                
                if (estado == Equipo.BAJA) {
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Este activo ya se encuentra dado de baja.");
                }
                if (estado == Equipo.EN_PRESTAMO) {
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "No puedes dar de baja un activo que está en préstamo. Registra primero su devolución.");
                }
                if (estado == Equipo.MANTENIMIENTO) {
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Este equipo está en mantenimiento. Finaliza el mantenimiento antes de darlo de baja.");
                }

                Integer reservaPendiente = jdbc.query("""
                        SELECT r.id_reserva
                        FROM reserva r
                        JOIN reserva_detalles rd ON rd.id_reserva = r.id_reserva
                        LEFT JOIN prestamo p ON p.id_reserva = r.id_reserva
                        WHERE rd.id_elemento = ? AND r.num_estado = 1
                          AND (p.id_reserva IS NULL OR p.cod_estado_prestamo = 1)
                        ORDER BY r.id_reserva
                        LIMIT 1
                        """, rs -> rs.next() ? rs.getInt(1) : null, id);

                if (reservaPendiente != null) {
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                                "Este equipo tiene la reserva #" + reservaPendiente + " pendiente de entrega. Entrégala o pide al docente que la cancele antes de darlo de baja."
                        );
                }

                ejecutarBaja(equipo, motivo, documento);
        }

        /**
         * Baja que nace del cierre de un mantenimiento. El equipo está en estado
         * Mantenimiento por definición, así que el guard de {@link #darDeBaja} que lo
         * prohíbe no aplica aquí, y la reserva pendiente ya se descartó al enviarlo a
         * mantenimiento. Comparte cuerpo con la baja normal para que la instantánea
         * restaurable y el movimiento sean exactamente los mismos.
         */
        @Transactional
        public void darDeBajaDesdeMantenimiento(Integer id, String motivo, String documento) {
                Equipo equipo = equipos.findById(id)
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Activo no encontrado."));

                if (equipo.getEstado().getCodEstadoElemento() == Equipo.BAJA) {
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Este activo ya se encuentra dado de baja.");
                }

                ejecutarBaja(equipo, motivo, documento);
        }

        /**
         * Devuelve a Activo el equipo cuyo mantenimiento se cerró como reparado. Si ya
         * no está en Mantenimiento no se le toca el estado —otro ticket pudo cerrarlo
         * antes—, pero el movimiento se registra igual para dejar rastro del cierre.
         */
        @Transactional
        public void devolverDeMantenimiento(Integer id, String documento, String detalle) {
                Equipo equipo = equipos.findById(id)
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Activo no encontrado."));

                if (equipo.getEstado().getCodEstadoElemento() == Equipo.BAJA) {
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                                "El equipo está dado de baja: no se puede cerrar su mantenimiento como reparado.");
                }

                if (equipo.getEstado().getCodEstadoElemento() == Equipo.MANTENIMIENTO) {
                        EstadoElemento activo = estados.findById(Equipo.ACTIVO)
                                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "No existe el estado Activo"));
                        equipo.cambiarEstado(activo);
                        equipos.save(equipo);
                }

                registrarMovimiento(id, "mantenimiento", "Equipo reparado y devuelto al servicio", documento, detalle);
        }

        /** Cuerpo común de la baja: instantánea restaurable, estado, componentes y movimiento. */
        private void ejecutarBaja(Equipo equipo, String motivo, String documento) {
                Integer id = equipo.getIdElemento();
                String motivoFinal = motivo == null || motivo.isBlank() ? "Baja de activo fijo" : motivo.trim();
                jdbc.update("""
                        INSERT INTO historial_bajas_general
                            (tipo_item, id_original, nombre, codigo_identificacion, modelo, descripcion,
                             cantidad, cod_tipo_elemento, cod_ubi_elemento, ubicacion, motivo)
                        VALUES ('activo', ?, ?, ?, ?, ?, 1, ?, ?, ?, ?)
                        """, 
                        id, 
                        equipo.getNombreElemento(),
                        equipo.getCodElemento() == null ? "EQ-" + id : equipo.getCodElemento(),
                        equipo.getModelo(), 
                        equipo.getDescripcion(), 
                        equipo.getTipo().getCodTipoElemento(),
                        equipo.getUbicacion().getCodUbiElemento(), 
                        equipo.getUbicacion().getUbicacion(),
                        motivoFinal
                );

                EstadoElemento baja = estados.findById(Equipo.BAJA)
                                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "No existe el estado Baja"));
                equipo.cambiarEstado(baja);
                equipos.save(equipo);

                // El modelo solo permite un nivel; al retirar el principal los componentes
                // quedan independientes.
                List<Equipo> componentes = equipos.findByPadreIdElementoOrderByCodElementoAsc(id);
                for (Equipo componente : componentes) {
                        componente.desvincular();
                        registrarMovimiento(
                                componente.getIdElemento(), 
                                "desvinculo", 
                                "Componente separado por la baja de su elemento principal", 
                                documento,
                                motivoFinal
                        );
                }
                equipos.saveAll(componentes);
                registrarMovimiento(
                        id, 
                        "baja", 
                        "Activo fijo dado de baja", 
                        documento, 
                        motivoFinal
                );
        }

        @Transactional
        public Map<String, Object> enviarMantenimiento(Integer id, Integer tipoMantenimiento, String descripcion,
                        String documento) {
                Equipo equipo = equipos.findById(id)
                                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Equipo no encontrado"));
                if (!equipo.estaActivo())
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Solo los equipos activos pueden enviarse a mantenimiento.");
                
                Integer reserva = jdbc.query(
                        """
                        SELECT r.id_reserva FROM reserva r JOIN reserva_detalles rd ON rd.id_reserva=r.id_reserva
                        LEFT JOIN prestamo p ON p.id_reserva=r.id_reserva
                        WHERE rd.id_elemento=? AND r.num_estado=1 AND (p.id_reserva IS NULL OR p.cod_estado_prestamo=1)
                        ORDER BY r.id_reserva LIMIT 1
                        """,
                                rs -> rs.next() ? rs.getInt(1) : null, id);

                if (reserva != null)
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                                        "El equipo tiene la reserva #" + reserva + " pendiente de entrega.");

                Integer tipoOk = jdbc.query(
                                "SELECT cod_tipo_mantenimiento FROM tipo_mantenimiento WHERE cod_tipo_mantenimiento=?",
                                rs -> rs.next() ? rs.getInt(1) : null, tipoMantenimiento);

                if (tipoOk == null)
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "El tipo de mantenimiento no existe.");
                Map<String, Object> mant = jdbc.queryForMap(
                        """
                        INSERT INTO mantenimiento(fecha,cod_tipo_mantenimiento,documento,id_elemento,elemento,serial,descripcion,cod_estado_mantenimiento)
                        VALUES (CURRENT_DATE,?,?,?,?,?,?,1) RETURNING id_mantenimiento,fecha,cod_tipo_mantenimiento,id_elemento,descripcion,cod_estado_mantenimiento
                        """,
                        tipoMantenimiento, 
                        documento, 
                        id, 
                        equipo.getNombreElemento(), 
                        equipo.getSerial(),
                        descripcion
                );
                EstadoElemento estado = estados.findById(Equipo.MANTENIMIENTO).orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "No existe el estado Mantenimiento"));

                equipo.cambiarEstado(estado);
                registrarMovimiento(
                        id, 
                        "mantenimiento", 
                        "Equipo enviado a mantenimiento", 
                        documento, 
                        descripcion
                );

                return mant;
        }

        // Apoyo
        private void validarUnicos(String codigo, String serial, Integer id) {
                if (codigo != null && !codigo.isBlank() && (id == null ? equipos.existsByCodElementoIgnoreCase(codigo) : equipos.existsByCodElementoIgnoreCaseAndIdElementoNot(codigo, id))) {
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Ya existe un elemento con ese código.");
                }
                if (serial != null && !serial.isBlank() && (id == null ? equipos.existsBySerialIgnoreCase(serial) : equipos.existsBySerialIgnoreCaseAndIdElementoNot(serial, id))) {
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Ya existe un elemento con ese serial.");
                }
        }

        private Equipo buscarPadreValido(Integer idPadre, Equipo actual) {
                if (idPadre == null) {
                        return null;
                }
                Equipo padre = equipos.findById(idPadre)
                        .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "El elemento principal seleccionado no existe."));

                if (actual != null && actual.getIdElemento().equals(idPadre)) {
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"Un elemento no puede pertenecer a sí mismo.");
                }
                if (padre.getEstado().getCodEstadoElemento() == Equipo.BAJA) {
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "El elemento principal está dado de baja.");
                }
                if (padre.esComponente()) {
                        throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "El elemento principal ya es componente de otro. Solo se permite un nivel.");
                }
                if (actual != null && !actual.esComponente() && !equipos.findByPadreIdElementoOrderByCodElementoAsc(actual.getIdElemento())
                        .isEmpty()) {throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Este elemento tiene componentes y no puede ser un componente de otro.");
                }
                return padre;
        }

        private String generarCodigo(Equipo equipo) {
                String limpio = equipo.getNombreElemento().replaceAll("[^A-Za-z0-9]", "").toUpperCase();
                String prefijo = limpio.isEmpty() ? "EQ" : limpio.substring(0, Math.min(3, limpio.length()));
                String base = prefijo + "-" + String.format("%03d", equipo.getIdElemento());
                String candidato = base;
                int sufijo = 1;
                while (equipos.existsByCodElementoIgnoreCase(candidato)) {
                        candidato = base + "-" + sufijo++;
                }
                return candidato;
        }

        private void registrarMovimiento(Integer id, String tipo, String descripcion,
                String documento, String motivo) {
                jdbc.update(
                        "INSERT INTO inventario_movimientos (id_elemento, tipo, descripcion, datos, documento, usuario) " + "VALUES (?, ?, ?, jsonb_build_object('motivo', CAST(? AS TEXT)), ?, ?)",
                        id, 
                        tipo, 
                        descripcion, 
                        motivo, 
                        documento, 
                        documento
                );
        }
}
