package com.banduairlines.dto.reportes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Consolidado del reporte de fidelización, millas y promociones")
public record ReporteFidelizacionResponse(
        LocalDate desde,
        LocalDate hasta,
        LocalDate fechaMinimaDisponible,
        String nivelSocio,
        Long promocionId,
        Kpis kpis,
        List<EvolucionDiaria> evolucionDiaria,
        List<SocioPorNivel> sociosPorNivel,
        List<EfectividadPromocion> efectividadPromociones,
        List<MovimientoMillasTipo> movimientosMillasPorTipo,
        BeneficiosPrograma beneficiosPrograma
) {
    public record Kpis(
            long nuevosSocios,
            BigDecimal deltaNuevosSociosPct,
            long sociosActivosTotales,
            BigDecimal deltaSociosActivosPct,
            long millasAcumuladas,
            BigDecimal deltaMillasAcumuladasPct,
            long millasCanjeadas,
            BigDecimal deltaMillasCanjeadasPct,
            long cuponesPromocionalesUsados,
            BigDecimal deltaCuponesUsadosPct,
            BigDecimal totalDescuentoClp
    ) {}

    public record EvolucionDiaria(
            LocalDate fecha,
            long millasAcumuladas,
            long millasCanjeadas,
            long nuevosSocios,
            long usosCupones
    ) {}

    public record SocioPorNivel(
            String nivel,
            long cantidadSocios,
            BigDecimal porcentaje
    ) {}

    public record EfectividadPromocion(
            String codigo,
            String tipoDescuento,
            BigDecimal valor,
            long usosActuales,
            Integer usosMaximos,
            BigDecimal totalDescontadoClp,
            BigDecimal ingresoGeneradoClp
    ) {}

    public record MovimientoMillasTipo(
            String tipo,
            String nombre,
            long millas
    ) {}

    public record BeneficiosPrograma(
            long vuelosPagadosConMillas,
            BigDecimal porcentajeBoletosConSocio
    ) {}
}
