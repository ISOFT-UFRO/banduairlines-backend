package com.banduairlines.dto.reportes;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.springframework.format.annotation.DateTimeFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "Filtros para el reporte comercial y de ventas")
public record FiltroReporteComercialRequest(

        @Schema(example = "2026-12-01")
        @NotNull(message = "La fecha desde es obligatoria")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate desde,

        @Schema(example = "2026-12-30")
        @NotNull(message = "La fecha hasta es obligatoria")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate hasta,

        @Positive(message = "rutaId debe ser mayor que cero")
        Long rutaId,

        @Positive(message = "packTarifarioId debe ser mayor que cero")
        Long packTarifarioId
) {
    @AssertTrue(message = "El período debe estar ordenado y contener como máximo 366 días")
    public boolean isPeriodoValido() {
        return desde == null || hasta == null ||
                (!hasta.isBefore(desde) && hasta.isBefore(LocalDate.MAX)
                        && ChronoUnit.DAYS.between(desde, hasta) < 366);
    }
}
