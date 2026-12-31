package com.banduairlines.dto.reportes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Consolidado del reporte operacional para dashboard administrativo")
public record ReporteOperacionalResponse(
        LocalDate desde,
        LocalDate hasta,
        LocalDate fechaMinimaDisponible,
        Long rutaId,
        String claseCabina,
        Kpis kpis,
        List<EvolucionDiaria> evolucionDiaria,
        List<EstadoVueloMetrica> desgloseEstados,
        List<RutaOperacional> rendimientoPorRuta,
        List<MotivoRetraso> motivosRetraso,
        ResumenEventosEstado eventosCambioEstado
) {
    public record Kpis(
            BigDecimal puntualidadOtpPct,
            BigDecimal deltaPuntualidadOtpPct,
            BigDecimal ocupacionPct,
            BigDecimal deltaOcupacionPct,
            long vuelosOperados,
            BigDecimal deltaVuelosPct,
            long pasajerosTransportados,
            BigDecimal deltaPasajerosPct,
            EstadoFlota flota
    ) {}

    public record EstadoFlota(
            long activas,
            long mantenimiento,
            long retiradas,
            long total
    ) {}

    public record EvolucionDiaria(
            LocalDate fecha,
            BigDecimal puntualidadOtpPct,
            BigDecimal retrasoPromedioMin,
            long vuelosOperados,
            long pasajeros
    ) {}

    public record EstadoVueloMetrica(
            String estado,
            long cantidad,
            BigDecimal porcentaje
    ) {}

    public record RutaOperacional(
            Long rutaId,
            String rutaIata,
            String origenDestino,
            long vuelos,
            BigDecimal ocupacionPct,
            long pasajeros,
            BigDecimal puntualidadOtpPct,
            BigDecimal retrasoPromedioMin
    ) {}

    public record MotivoRetraso(
            String motivo,
            long minutosAcumulados,
            long cantidadEventos
    ) {}

    public record ResumenEventosEstado(
            long cambiosManuales,
            long cambiosSistema,
            long totalEventos
    ) {}
}
