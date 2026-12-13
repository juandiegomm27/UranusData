package com.uranusdata.inventario.equipos.service;

import com.uranusdata.inventario.equipos.domain.Equipo;
import com.uranusdata.inventario.equipos.dto.EquipoResponse;
import com.uranusdata.inventario.equipos.dto.FiltroEquipos;
import com.uranusdata.inventario.equipos.dto.OpcionesResponse;
import com.uranusdata.inventario.equipos.repository.EquipoRepository;
import com.uranusdata.inventario.equipos.repository.EstadoElementoRepository;
import com.uranusdata.inventario.equipos.repository.MarcaRepository;
import com.uranusdata.inventario.equipos.repository.TipoElementoRepository;
import com.uranusdata.inventario.equipos.repository.UbiElementoRepository;
import com.uranusdata.shared.web.ApiException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultas de los activos fijos. Separado de {@link EquipoService} por lo que
 * hace cada uno: aquí nada cambia la base de datos.
 */
@Service
public class EquipoConsultaService {

        private static final int POR_PAGINA_POR_DEFECTO = 15;
        private static final int MAXIMO_POR_PAGINA = 100;

        private final EquipoRepository equipos;
        private final TipoElementoRepository tipos;
        private final MarcaRepository marcas;
        private final EstadoElementoRepository estados;
        private final UbiElementoRepository ubicaciones;
        private final JdbcTemplate jdbc;

        public EquipoConsultaService(EquipoRepository equipos,
                        TipoElementoRepository tipos,
                        MarcaRepository marcas,
                        EstadoElementoRepository estados,
                        UbiElementoRepository ubicaciones,
                        JdbcTemplate jdbc) {

                this.equipos = equipos;
                this.tipos = tipos;
                this.marcas = marcas;
                this.estados = estados;
                this.ubicaciones = ubicaciones;
                this.jdbc = jdbc;
        }

        @Transactional(readOnly = true)
        public List<Map<String, Object>> historialMantenimiento(Integer id) {
                if (!equipos.existsById(id))
                        throw new ApiException(HttpStatus.NOT_FOUND, "Equipo no encontrado");
                return jdbc.queryForList("""
                                SELECT m.*, tm.tipo AS tipo_mantenimiento, em.estado AS estado_mantenimiento
                                FROM mantenimiento m JOIN tipo_mantenimiento tm USING(cod_tipo_mantenimiento)
                                JOIN estado_mantenimiento em USING(cod_estado_mantenimiento)
                                WHERE id_elemento=? ORDER BY fecha DESC,id_mantenimiento DESC
                                """, id);
        }

        @Transactional(readOnly = true)
        public Map<String, Object> movimientos(Integer id, Integer page, Integer perPage) {
                if (!equipos.existsById(id))
                        throw new ApiException(HttpStatus.NOT_FOUND, "Equipo no encontrado");
                int tam = perPage == null || perPage < 1 ? 10 : Math.min(perPage, 100);
                int pag = page == null || page < 1 ? 1 : page;
                long total = jdbc.queryForObject("SELECT count(*) FROM inventario_movimientos WHERE id_elemento=?",
                                Long.class,
                                id);
                List<Map<String, Object>> filas = jdbc.queryForList(
                                "SELECT * FROM inventario_movimientos WHERE id_elemento=? ORDER BY fecha DESC,id_movimiento DESC LIMIT ? OFFSET ?",
                                id, tam, (pag - 1) * tam);
                return Map.of("data", filas, "total", total, "current_page", pag, "per_page", tam, "last_page",
                                Math.max(1, (int) Math.ceil((double) total / tam)));
        }

        /** Los cuatro catálogos de los desplegables, en una sola respuesta. */
        @Transactional(readOnly = true)
        public OpcionesResponse opciones() {
                return new OpcionesResponse(
                        tipos.findAllByOrderByTipoAsc().stream().map(t -> new OpcionesResponse.Tipo(t.getCodTipoElemento(), t.getTipo())).toList(),
                        marcas.findAllByOrderByMarcaAsc().stream().map(m -> new OpcionesResponse.Marca(m.getCodMarca(), m.getMarca())).toList(),
                        estados.findAllByOrderByEstadoAsc().stream().map(e -> new OpcionesResponse.Estado(e.getCodEstadoElemento(), e.getEstado())).toList(),
                        ubicaciones.findAllByOrderByUbicacionAsc().stream().map(u -> new OpcionesResponse.Ubicacion(u.getCodUbiElemento(), u.getUbicacion())).toList(),
                         
                        jdbc.query(
                                "SELECT cod_tipo_mantenimiento,tipo FROM tipo_mantenimiento ORDER BY tipo", 
                                (rs, n) -> Map.of(
                                        "cod_tipo_mantenimiento", 
                                        rs.getInt(1), 
                                        "tipo_mantenimiento",
                                         rs.getString(2))
                                )
                );
        }

        /**
         * Sin paginar y en entidad, que es lo que necesita el Excel. Comparte el
         * predicado con el listado para que no se puedan desincronizar.
         */
        @Transactional(readOnly = true)
        public List<Equipo> listarSinPaginar(FiltroEquipos filtro) {
                return equipos.findAllByOrderByCodElementoAsc().stream().filter(filtro.comoPredicado()).toList();
        }

        /**
         * Filtra y pagina en memoria a propósito: así el conteo de componentes sale
         * del mismo listado y no hace falta una consulta por equipo.
         */
        @Transactional(readOnly = true)
        public Page<EquipoResponse> listar(FiltroEquipos filtro, Integer pagina, Integer porPagina) {
                List<Equipo> todos = equipos.findAllByOrderByCodElementoAsc();

                // Cuántos componentes tiene cada equipo, contados de una pasada.
                Map<Integer, Integer> componentesPorPadre = contarComponentes(todos);

                List<EquipoResponse> filtrados = todos.stream().filter(filtro.comoPredicado())
                        .map(e -> EquipoResponse.resumen(e, componentesPorPadre.getOrDefault(e.getIdElemento(), 0))).toList();

                return paginar(filtrados, pagina, porPagina);
        }

        /**
         * El detalle por id, que es como lo pide el frontend: la tabla guarda
         * id_elemento en cada fila y navega con ese número.
         */
        @Transactional(readOnly = true)
        public EquipoResponse detallePorId(Integer idElemento) {
                Equipo equipo = equipos.findById(idElemento).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Equipo no encontrado"));
                return conComponentes(equipo);
        }

        /** El mismo detalle, buscando por el código visible (PORT-001). */
        @Transactional(readOnly = true)
        public EquipoResponse detallePorCodigo(String codElemento) {
                Equipo equipo = equipos.findByCodElementoIgnoreCase(codElemento).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Equipo no encontrado"));
                return conComponentes(equipo);
        }

        /**
         * Deja fuera el propio equipo, los que ya son componentes de otro y los
         * que tienen componentes: la jerarquía es de un solo nivel.
         */
        @Transactional(readOnly = true)
        public List<EquipoResponse> candidatosAComponente(Integer idElemento) {
                Equipo principal = equipos.findById(idElemento).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Equipo no encontrado"));

                List<Equipo> todos = equipos.findAllByOrderByCodElementoAsc();
                Map<Integer, Integer> componentesPorPadre = contarComponentes(todos);

                return todos.stream()
                                .filter(e -> !e.getIdElemento().equals(principal.getIdElemento()))
                                .filter(e -> !e.esComponente())
                                .filter(e -> componentesPorPadre.getOrDefault(e.getIdElemento(), 0) == 0)
                                .map(e -> EquipoResponse.resumen(e, 0))
                                .toList();
        }

        // Apoyo
        private EquipoResponse conComponentes(Equipo equipo) {
                List<EquipoResponse> componentes = equipos
                        .findByPadreIdElementoOrderByCodElementoAsc(equipo.getIdElemento())
                        .stream()
                        .map(c -> EquipoResponse.resumen(c, 0))
                        .toList();

                return EquipoResponse.detalle(equipo, componentes);
        }

        /** id del padre -> cuántos componentes cuelgan de él. */
        private static Map<Integer, Integer> contarComponentes(List<Equipo> todos) {
                Map<Integer, Integer> cuenta = new LinkedHashMap<>();
                for (Equipo e : todos) {
                        if (e.esComponente()) {
                                cuenta.merge(e.getPadre().getIdElemento(), 1, Integer::sum);
                        }
                }
                return cuenta;
        }

        /** Corta la lista ya filtrada en la página pedida. */
        private static Page<EquipoResponse> paginar(List<EquipoResponse> filas,
                        Integer pagina, Integer porPagina) {
                int tamano = (porPagina == null || porPagina < 1) ? POR_PAGINA_POR_DEFECTO : Math.min(porPagina, MAXIMO_POR_PAGINA);
                int indice = (pagina == null || pagina < 1) ? 0 : pagina - 1;

                Pageable peticion = PageRequest.of(indice, tamano);

                int desde = indice * tamano;
                if (desde >= filas.size()) {
                        // Página más allá del final: se devuelve vacía, no un error.
                        return new PageImpl<>(new ArrayList<>(), peticion, filas.size());
                }
                int hasta = Math.min(desde + tamano, filas.size());

                return new PageImpl<>(filas.subList(desde, hasta), peticion, filas.size());
        }
}
