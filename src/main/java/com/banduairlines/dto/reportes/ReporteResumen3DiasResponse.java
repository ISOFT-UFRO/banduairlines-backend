package com.banduairlines.dto.reportes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Consolidado diario y de KPIs para el resumen operativo y comercial de 3 días")
public record ReporteResumen3DiasResponse(
        LocalDate desde,
        LocalDate hasta,
        LocalDate fechaMinimaDisponible,
        Kpis kpis,
        List<DiaResumen> dias
) {
    public record Kpis(
            BigDecimal ingresosTotalesClp,
            BigDecimal deltaIngresosPct,
            BigDecimal ocupacionPromedioPct,
            BigDecimal deltaOcupacionPct,
            BigDecimal puntualidadOtpPct,
            BigDecimal deltaPuntualidadOtpPct,
            long pasajerosTransportados,
            BigDecimal deltaPasajerosPct,
            long vuelosOperados,
            BigDecimal deltaVuelosPct
    ) {}

    public record DiaResumen(
            LocalDate fecha,
            BigDecimal ingresosClp,
            BigDecimal ingresoTarifasClp,
            BigDecimal ingresosExtrasClp,
            long pasajeros,
            BigDecimal ocupacionPct,
            long vuelosTotales,
            long vuelosEnHora,
            long vuelosRetrasados,
            long vuelosProgramados,
            long vuelosEnCurso,
            BigDecimal puntualidadOtpPct,
            BigDecimal retrasoPromedioMin,
            long transaccionesExitosas,
            String observacion
    ) {}
}
