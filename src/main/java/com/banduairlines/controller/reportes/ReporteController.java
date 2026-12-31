package com.banduairlines.controller.reportes;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.banduairlines.dto.reportes.DashboardRequest;
import com.banduairlines.dto.reportes.EstadisticasComercialesResponse;
import com.banduairlines.dto.reportes.FiltroEstadisticasRequest;
import com.banduairlines.dto.reportes.FiltroReporteComercialRequest;
import com.banduairlines.dto.reportes.FiltroReporteFidelizacionRequest;
import com.banduairlines.dto.reportes.FiltroReporteFinancieroRequest;
import com.banduairlines.dto.reportes.FiltroReporteOperacionalRequest;
import com.banduairlines.dto.reportes.ReporteComercialResponse;
import com.banduairlines.dto.reportes.ReporteFidelizacionResponse;
import com.banduairlines.dto.reportes.ReporteFinancieroResponse;
import com.banduairlines.dto.reportes.ReporteGeneralResponse;
import com.banduairlines.dto.reportes.ReporteOperacionalResponse;
import com.banduairlines.dto.reportes.ReporteResponse;
import com.banduairlines.dto.reportes.ReporteResumen3DiasResponse;
import com.banduairlines.dto.reportes.ResumenMensualResponse;
import com.banduairlines.service.reportes.ReporteComercialService;
import com.banduairlines.service.reportes.ReporteFidelizacionService;
import com.banduairlines.service.reportes.ReporteFinancieroService;
import com.banduairlines.service.reportes.ReporteGeneralService;
import com.banduairlines.service.reportes.ReporteOperacionalService;
import com.banduairlines.service.reportes.ReporteResumen3DiasService;
import com.banduairlines.service.reportes.ReporteService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/admin/reportes")
@Tag(
        name = "Reportes - Estadísticas Comerciales",
        description = "Indicadores comerciales consolidados de vuelos, reservas y pagos")
public class ReporteController {
    private final ReporteService reporteService;
    private final ReporteGeneralService reporteGeneralService;
    private final ReporteOperacionalService reporteOperacionalService;
    private final ReporteComercialService reporteComercialService;
    private final ReporteFinancieroService reporteFinancieroService;
    private final ReporteFidelizacionService reporteFidelizacionService;
    private final ReporteResumen3DiasService reporteResumen3DiasService;

    public ReporteController(
            ReporteService reporteService,
            ReporteGeneralService reporteGeneralService,
            ReporteOperacionalService reporteOperacionalService,
            ReporteComercialService reporteComercialService,
            ReporteFinancieroService reporteFinancieroService,
            ReporteFidelizacionService reporteFidelizacionService,
            ReporteResumen3DiasService reporteResumen3DiasService) {
        this.reporteService = reporteService;
        this.reporteGeneralService = reporteGeneralService;
        this.reporteOperacionalService = reporteOperacionalService;
        this.reporteComercialService = reporteComercialService;
        this.reporteFinancieroService = reporteFinancieroService;
        this.reporteFidelizacionService = reporteFidelizacionService;
        this.reporteResumen3DiasService = reporteResumen3DiasService;
    }

    @GetMapping("/filtros")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(
            summary = "Consultar estadísticas comerciales",
            description = "Permite filtrar ventas, ingresos, ocupación, rutas, estados, pasajeros y tarifas.")
    public ResponseEntity<EstadisticasComercialesResponse> obtener(
            @Valid @ModelAttribute FiltroEstadisticasRequest filtro) {
        return ResponseEntity.ok(reporteService.obtener(filtro));
    }

    @GetMapping("/historial")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(
            summary = "Listar resúmenes mensuales históricos",
            description = "Entrega todos los periodos históricos disponibles para que el usuario seleccione uno y acceda posteriormente al detalle del RF4.")
    public ResponseEntity<List<ResumenMensualResponse>> listar() {
        return ResponseEntity.ok(reporteService.listar());
    }

    @GetMapping("/detalle")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(
            summary = "Obtener detalle de reporte por fecha",
            description = "Consulta el detalle de reportes para una fecha específica.")
    public ResponseEntity<ReporteResponse> obtenerDetalle(
            @RequestParam("fecha")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fecha) {
        return ResponseEntity.ok(reporteService.obtenerPorFecha(fecha));
    }

    @GetMapping("/general")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(
            summary = "Obtener reporte general consolidado",
            description = "Entrega KPIs, evolución diaria, ingresos por pack, top 5 rutas, extras y estado de flota.")
    public ResponseEntity<ReporteGeneralResponse> obtenerGeneral(
            @Valid @ModelAttribute DashboardRequest request) {
        return ResponseEntity.ok(reporteGeneralService.obtener(request.desde(), request.hasta()));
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

