package com.banduairlines.dto.reportes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Consolidado del reporte comercial y de ventas")
public record ReporteComercialResponse(
        LocalDate desde,
        LocalDate hasta,
        LocalDate fechaMinimaDisponible,
        Long rutaId,
        Long packTarifarioId,
        Kpis kpis,
        List<EvolucionDiaria> evolucionDiaria,
        List<VentaPackCabina> ventasPorPackYCabina,
        List<RutaRentable> rutasRentables,
        List<IngresoExtra> ingresosPorExtras,
        ResumenComprasExtras resumenComprasExtras
) {
    public record Kpis(
            BigDecimal ingresosTotalesClp,
            BigDecimal deltaIngresosPct,
            long boletosVendidos,
            BigDecimal deltaBoletosPct,
            BigDecimal ticketPromedioClp,
            BigDecimal deltaTicketPromedioPct,
            BigDecimal ingresosExtrasClp,
            BigDecimal deltaExtrasPct,
            BigDecimal porcentajeExtrasSobreVentas,
            BigDecimal ocupacionComercialPct,
            BigDecimal deltaOcupacionPct
    ) {}

    public record EvolucionDiaria(
            LocalDate fecha,
            BigDecimal ingresosClp,
            long boletosVendidos
    ) {}

    public record VentaPackCabina(
            String etiqueta,
            long cantidadBoletos,
            BigDecimal porcentaje,
            BigDecimal ingresosClp
    ) {}

    public record RutaRentable(
            Long rutaId,
            String rutaIata,
            String origenDestino,
            long boletosVendidos,
            BigDecimal ocupacionPct,
            BigDecimal ingresoTarifasClp,
            BigDecimal ingresoExtrasClp,
            BigDecimal totalRecaudadoClp
    ) {}

    public record IngresoExtra(
            String tipo,
            String nombre,
            BigDecimal ingresosClp,
            long cantidad
    ) {}

    public record ResumenComprasExtras(
            BigDecimal porcentajePasajerosConExtras,
            BigDecimal promedioExtrasPorBoletoClp
    ) {}
}
