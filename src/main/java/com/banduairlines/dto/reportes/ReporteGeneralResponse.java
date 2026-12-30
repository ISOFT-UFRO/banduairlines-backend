package com.banduairlines.dto.reportes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Consolidado general de KPIs, series, rutas, extras y flota")
public record ReporteGeneralResponse(
        Kpis kpis,
        List<EvolucionDiaria> evolucionDiaria,
        List<IngresoPorPack> ingresosPorPack,
        List<TopRuta> topRutas,
        List<ExtraMetrica> extras,
        Map<String, Long> estadoFlota
) {
    public record Kpis(
            BigDecimal ingresosTotales,
            long boletosVendidos,
            BigDecimal ingresosExtras,
            BigDecimal loadFactorPct,
            BigDecimal puntualidadOtpPct
    ) {}

    public record EvolucionDiaria(
            LocalDate fecha,
            BigDecimal ingresosClp,
            long boletosVendidos
    ) {}

    public record IngresoPorPack(
            String pack,
            String claseCabina,
            long boletos,
            BigDecimal ingresosClp
    ) {}

    public record TopRuta(
            String rutaIata,
            String origenDestino,
            long vuelosOperados,
            long pasajeros,
            BigDecimal ocupacionPct,
            BigDecimal puntualidadPct,
            BigDecimal ingresosTotales
    ) {}

    public record ExtraMetrica(
            String tipo,
            long unidades,
            BigDecimal ingresosClp
    ) {}
}
