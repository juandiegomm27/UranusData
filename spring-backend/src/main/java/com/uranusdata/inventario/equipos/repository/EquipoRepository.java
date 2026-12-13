package com.uranusdata.inventario.equipos.repository;

import com.uranusdata.inventario.equipos.domain.Equipo;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EquipoRepository extends JpaRepository<Equipo, Integer> {

    /**
     * El @EntityGraph trae catálogos y padre en la misma consulta: sin él
     * saldría una consulta por equipo y otra por cada relación suya.
     */
    @EntityGraph(attributePaths = { "tipo", "marca", "estado", "ubicacion", "padre" })
    List<Equipo> findAllByOrderByCodElementoAsc();

    @EntityGraph(attributePaths = { "tipo", "marca", "estado", "ubicacion", "padre" })
    Optional<Equipo> findByCodElementoIgnoreCase(String codElemento);

    /** Los componentes de un equipo. */
    @EntityGraph(attributePaths = { "tipo", "marca", "estado", "ubicacion" })
    List<Equipo> findByPadreIdElementoOrderByCodElementoAsc(Integer idPadre);

    boolean existsByCodElementoIgnoreCase(String codElemento);

    boolean existsBySerialIgnoreCase(String serial);

    boolean existsByCodElementoIgnoreCaseAndIdElementoNot(String codElemento, Integer idElemento);

    boolean existsBySerialIgnoreCaseAndIdElementoNot(String serial, Integer idElemento);
}
