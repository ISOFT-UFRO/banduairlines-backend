package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.ReporteResumen3DiasResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.repository.ReporteResumen3DiasRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
public class ReporteResumen3DiasServiceImpl implements ReporteResumen3DiasService {

    private final ReporteResumen3DiasRepository repository;

    public ReporteResumen3DiasServiceImpl(ReporteResumen3DiasRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteResumen3DiasResponse obtener(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null || hasta.isBefore(desde)
                || hasta.isEqual(LocalDate.MAX) || ChronoUnit.DAYS.between(desde, hasta) >= 366) {
            throw new ReglaNegocioException("El período debe estar ordenado y contener como máximo 366 días");
        }

        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();

        long diasPeriodo = ChronoUnit.DAYS.between(desde, hasta) + 1;
        LocalDateTime inicioAnterior = desde.minusDays(diasPeriodo).atStartOfDay();
        LocalDateTime finAnteriorExclusivo = inicio;

        var act = repository.obtenerKpisPeriodo(inicio, finExclusivo);
        var ant = repository.obtenerKpisPeriodo(inicioAnterior, finAnteriorExclusivo);

        BigDecimal ingresosActual = ceroSiNull(act != null ? act.getIngresosTotalesClp() : null);
        BigDecimal ingresosAnterior = ceroSiNull(ant != null ? ant.getIngresosTotalesClp() : null);

        BigDecimal ocupacionActual = ceroSiNull(act != null ? act.getOcupacionPromedioPct() : null);
        BigDecimal ocupacionAnterior = ceroSiNull(ant != null ? ant.getOcupacionPromedioPct() : null);
        long capacidadAnterior = valor(ant != null ? ant.getCapacidadTotal() : null);

        BigDecimal otpActual = ceroSiNull(act != null ? act.getPuntualidadOtpPct() : null);
        BigDecimal otpAnterior = ceroSiNull(ant != null ? ant.getPuntualidadOtpPct() : null);

        long pasajerosActual = valor(act != null ? act.getPasajerosTransportados() : null);
        long pasajerosAnterior = valor(ant != null ? ant.getPasajerosTransportados() : null);

        long vuelosActual = valor(act != null ? act.getVuelosOperados() : null);
        long vuelosAnterior = valor(ant != null ? ant.getVuelosOperados() : null);

        var kpis = new ReporteResumen3DiasResponse.Kpis(
                ingresosActual,
                variacionPct(ingresosActual, ingresosAnterior),
                ocupacionActual,
                capacidadAnterior > 0L
                        ? ocupacionActual.subtract(ocupacionAnterior).setScale(1, RoundingMode.HALF_UP)
                        : null,
                otpActual,
                vuelosAnterior > 0L
                        ? otpActual.subtract(otpAnterior).setScale(1, RoundingMode.HALF_UP)
                        : null,
                pasajerosActual,
                variacionPct(BigDecimal.valueOf(pasajerosActual), BigDecimal.valueOf(pasajerosAnterior)),
                vuelosActual,
                variacionPct(BigDecimal.valueOf(vuelosActual), BigDecimal.valueOf(vuelosAnterior))
        );

        var dias = repository.obtenerResumenPorDia(desde, hasta, inicio, finExclusivo).stream()
                .map(d -> new ReporteResumen3DiasResponse.DiaResumen(
                        d.getFecha(),
                        ceroSiNull(d.getIngresosClp()),
                        ceroSiNull(d.getIngresoTarifasClp()),
                        ceroSiNull(d.getIngresosExtrasClp()),
                        valor(d.getPasajeros()),
                        ceroSiNull(d.getOcupacionPct()),
                        valor(d.getVuelosTotales()),
                        valor(d.getVuelosEnHora()),
                        valor(d.getVuelosRetrasados()),
                        valor(d.getVuelosProgramados()),
                        valor(d.getVuelosEnCurso()),
                        ceroSiNull(d.getPuntualidadOtpPct()),
                        ceroSiNull(d.getRetrasoPromedioMin()),
                        valor(d.getTransaccionesExitosas()),
                        d.getObservacion()))
                .toList();

        return new ReporteResumen3DiasResponse(desde, hasta, kpis, dias);
    }

    private BigDecimal variacionPct(BigDecimal actual, BigDecimal anterior) {
        if (anterior == null || anterior.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return actual.subtract(anterior)
                .multiply(BigDecimal.valueOf(100))
                .divide(anterior, 1, RoundingMode.HALF_UP);
    }

    private BigDecimal ceroSiNull(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private long valor(Long valor) {
        return valor != null ? valor : 0L;
    }
}
