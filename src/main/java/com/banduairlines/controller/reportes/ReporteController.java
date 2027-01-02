package com.banduairlines.controller.reportes;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.banduairlines.dto.reportes.DashboardRequest;
import com.banduairlines.dto.reportes.FiltroReporteComercialRequest;
import com.banduairlines.dto.reportes.FiltroReporteFidelizacionRequest;
import com.banduairlines.dto.reportes.FiltroReporteFinancieroRequest;
import com.banduairlines.dto.reportes.FiltroReporteOperacionalRequest;
import com.banduairlines.dto.reportes.ReporteComercialResponse;
import com.banduairlines.dto.reportes.ReporteFidelizacionResponse;
import com.banduairlines.dto.reportes.ReporteFinancieroResponse;
import com.banduairlines.dto.reportes.ReporteOperacionalResponse;
import com.banduairlines.dto.reportes.ReporteResumen3DiasResponse;
import com.banduairlines.service.reportes.ReporteComercialService;
import com.banduairlines.service.reportes.ReporteFidelizacionService;
import com.banduairlines.service.reportes.ReporteFinancieroService;
import com.banduairlines.service.reportes.ReporteOperacionalService;
import com.banduairlines.service.reportes.ReporteResumen3DiasService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/admin/reportes")
@Tag(
        name = "Reportes",
        description = "Reportes ejecutivos, operacionales, comerciales, financieros y de fidelización")
public class ReporteController {
    private final ReporteOperacionalService reporteOperacionalService;
    private final ReporteComercialService reporteComercialService;
    private final ReporteFinancieroService reporteFinancieroService;
    private final ReporteFidelizacionService reporteFidelizacionService;
    private final ReporteResumen3DiasService reporteResumen3DiasService;

    public ReporteController(
            ReporteOperacionalService reporteOperacionalService,
            ReporteComercialService reporteComercialService,
            ReporteFinancieroService reporteFinancieroService,
            ReporteFidelizacionService reporteFidelizacionService,
            ReporteResumen3DiasService reporteResumen3DiasService) {
        this.reporteOperacionalService = reporteOperacionalService;
        this.reporteComercialService = reporteComercialService;
        this.reporteFinancieroService = reporteFinancieroService;
        this.reporteFidelizacionService = reporteFidelizacionService;
        this.reporteResumen3DiasService = reporteResumen3DiasService;
    }

    @GetMapping("/operacional")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(
            summary = "Obtener reporte operacional",
            description = "Entrega puntualidad (OTP), ocupación, vuelos operados, pasajeros, flota, evolución diaria, desglose de estados, top 5 rutas, motivos de retraso y eventos de seguimiento.")
    public ResponseEntity<ReporteOperacionalResponse> obtenerOperacional(
            @Valid @ModelAttribute FiltroReporteOperacionalRequest filtro) {
        return ResponseEntity.ok(reporteOperacionalService.obtener(filtro));
    }

    @GetMapping("/comercial")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(
            summary = "Obtener reporte comercial y de ventas",
            description = "Entrega KPIs de ventas, ticket promedio, extras, ocupación comercial, evolución diaria, distribución por pack/cabina y rutas más rentables.")
    public ResponseEntity<ReporteComercialResponse> obtenerComercial(
            @Valid @ModelAttribute FiltroReporteComercialRequest filtro) {
        return ResponseEntity.ok(reporteComercialService.obtener(filtro));
    }

    @GetMapping("/financiero")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(
            summary = "Obtener reporte financiero y de pagos",
            description = "Entrega recaudación confirmada, transacciones Flow, tasa de éxito, reservas expiradas, flujo diario, medios de pago, conciliación reciente y gestión de cupones.")
    public ResponseEntity<ReporteFinancieroResponse> obtenerFinanciero(
            @Valid @ModelAttribute FiltroReporteFinancieroRequest filtro) {
        return ResponseEntity.ok(reporteFinancieroService.obtener(filtro));
    }

    @GetMapping("/fidelizacion")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(
            summary = "Obtener reporte de fidelización y promociones",
            description = "Entrega socios por nivel, evolución de millas, efectividad de promociones, movimientos por tipo y beneficios del programa.")
    public ResponseEntity<ReporteFidelizacionResponse> obtenerFidelizacion(
            @Valid @ModelAttribute FiltroReporteFidelizacionRequest filtro) {
        return ResponseEntity.ok(reporteFidelizacionService.obtener(filtro));
    }

    @GetMapping("/resumen-3dias")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(
            summary = "Obtener resumen diario operativo y comercial",
            description = "Entrega KPIs comparativos y el detalle día por día dentro del rango seleccionado.")
    public ResponseEntity<ReporteResumen3DiasResponse> obtenerResumen3Dias(
            @Valid @ModelAttribute DashboardRequest request) {
        return ResponseEntity.ok(reporteResumen3DiasService.obtener(request.desde(), request.hasta()));
    }
}

