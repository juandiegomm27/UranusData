package com.uranusdata.dashboard.service;

import com.uranusdata.dashboard.repository.DashboardRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Junta los números del panel en la forma que espera el frontend. Las
 * consultas viven en {@link DashboardRepository}.
 */
@Service
public class DashboardService {

    private static final int STOCK_BAJO_MAXIMO = 5;
    private static final int FILAS_EN_LISTAS = 5;

    private final DashboardRepository repositorio;

    public DashboardService(DashboardRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> resumen() {
        Map<String, Object> conteos = repositorio.conteosDeInventario();
        Long accesorios = repositorio.totalUnidadesDeAccesorios();
        List<Map<String, Object>> porEstado = repositorio.equiposPorEstado();
        List<Map<String, Object>> porMes = repositorio.movimientosPorMes();
        List<Map<String, Object>> ultimos = repositorio.ultimosMovimientos(FILAS_EN_LISTAS);
        List<Map<String, Object>> stockBajo =
                repositorio.accesoriosConStockBajo(STOCK_BAJO_MAXIMO, FILAS_EN_LISTAS);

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
