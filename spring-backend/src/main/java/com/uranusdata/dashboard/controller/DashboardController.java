package com.uranusdata.dashboard.controller;

import com.uranusdata.dashboard.service.DashboardService;
import com.uranusdata.shared.web.ApiResponse;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Datos del panel de inicio (Gerente y Técnico).
 * Ruta final: GET /api/dashboard/resumen
 */
@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/resumen")
    @PreAuthorize("hasAnyRole('Tecnico','Gerente')")
    public ApiResponse<Map<String, Object>> resumen() {
        return ApiResponse.ok(dashboard.resumen(), null);
    }
}
