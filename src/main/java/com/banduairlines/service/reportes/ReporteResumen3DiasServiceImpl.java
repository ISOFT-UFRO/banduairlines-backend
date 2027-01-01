package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.ReporteResumen3DiasResponse;
import com.banduairlines.repository.ReporteResumen3DiasRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.banduairlines.service.reportes.MetricasReportesHelper.ceroSiNull;
import static com.banduairlines.service.reportes.MetricasReportesHelper.diferenciaPuntosPct;
import static com.banduairlines.service.reportes.MetricasReportesHelper.valor;
import static com.banduairlines.service.reportes.MetricasReportesHelper.variacionPct;

@Service
public class ReporteResumen3DiasServiceImpl implements ReporteResumen3DiasService {

    private final ReporteResumen3DiasRepository repository;

    public ReporteResumen3DiasServiceImpl(ReporteResumen3DiasRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteResumen3DiasResponse obtener(LocalDate desde, LocalDate hasta) {
        var rango = RangoFechasReportes.normalizar(desde, hasta);
        LocalDate desdeNormalizado = rango.desde();
        LocalDate hastaNormalizado = rango.hasta();

        LocalDateTime inicio = rango.inicio();
        LocalDateTime finExclusivo = rango.finExclusivo();
        LocalDateTime inicioAnterior = rango.inicioAnteriorDt();
        LocalDateTime finAnteriorExclusivo = inicio;

        LocalDate fechaMinimaDisponible = repository.obtenerFechaMinimaDisponible();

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
                diferenciaPuntosPct(ocupacionActual, ocupacionAnterior, capacidadAnterior > 0L),
                otpActual,
                diferenciaPuntosPct(otpActual, otpAnterior, vuelosAnterior > 0L),
                pasajerosActual,
                variacionPct(pasajerosActual, pasajerosAnterior),
                vuelosActual,
                variacionPct(vuelosActual, vuelosAnterior)
        );

        var dias = repository.obtenerResumenPorDia(desdeNormalizado, hastaNormalizado, inicio, finExclusivo).stream()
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

        return new ReporteResumen3DiasResponse(desdeNormalizado, hastaNormalizado, fechaMinimaDisponible, kpis, dias);
    }
}
