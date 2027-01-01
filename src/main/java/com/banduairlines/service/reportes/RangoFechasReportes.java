package com.banduairlines.service.reportes;

import com.banduairlines.exception.ReglaNegocioException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * Utilidad interna para validar y normalizar rangos de fechas en reportes,
 * asegurando orden cronológico y tope máximo en la fecha actual de Chile.
 */
final class RangoFechasReportes {

    static final ZoneId ZONA_CHILE = ZoneId.of("America/Santiago");

    private RangoFechasReportes() {
    }

    static RangoNormalizado normalizar(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null || hasta.isBefore(desde) || !hasta.isBefore(LocalDate.MAX)) {
            throw new ReglaNegocioException("La fecha desde no puede ser posterior a la fecha hasta");
        }
        LocalDate hoy = LocalDate.now(ZONA_CHILE);
        if (desde.isAfter(hoy)) {
            throw new ReglaNegocioException("La fecha desde no puede ser posterior al día de hoy");
        }
        LocalDate hastaNormalizado = hasta.isAfter(hoy) ? hoy : hasta;
        long diasPeriodo = ChronoUnit.DAYS.between(desde, hastaNormalizado) + 1;
        LocalDate inicioAnterior = desde.toEpochDay() - diasPeriodo < LocalDate.MIN.toEpochDay()
                ? LocalDate.MIN
                : desde.minusDays(diasPeriodo);
        return new RangoNormalizado(desde, hastaNormalizado, diasPeriodo, inicioAnterior);
    }

    record RangoNormalizado(
            LocalDate desde,
            LocalDate hasta,
            long diasPeriodo,
            LocalDate inicioAnterior
    ) {
        LocalDateTime inicio() {
            return desde.atStartOfDay();
        }

        LocalDateTime finExclusivo() {
            return hasta.plusDays(1).atStartOfDay();
        }

        LocalDateTime inicioAnteriorDt() {
            return inicioAnterior.atStartOfDay();
        }
    }
}
