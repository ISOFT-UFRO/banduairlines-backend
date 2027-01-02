package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.ReporteResumen3DiasResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.repository.ReporteResumen3DiasRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReporteResumen3DiasServiceImplTest {

    @Mock
    private ReporteResumen3DiasRepository repository;

    @InjectMocks
    private ReporteResumen3DiasServiceImpl service;

    @Test
    void obtener_consolidaKpisDeltasYDias() {
        LocalDate desde = LocalDate.of(2026, 12, 29);
        LocalDate hasta = LocalDate.of(2026, 12, 31);
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();
        LocalDateTime inicioAnt = LocalDate.of(2026, 12, 26).atStartOfDay();

        var act = mock(ReporteResumen3DiasRepository.KpisResumen3DiasProjection.class);
        when(act.getIngresosTotalesClp()).thenReturn(new BigDecimal("12000000"));
        when(act.getOcupacionPromedioPct()).thenReturn(new BigDecimal("86.2"));
        when(act.getPuntualidadOtpPct()).thenReturn(new BigDecimal("91.0"));
        when(act.getPasajerosTransportados()).thenReturn(1500L);
        when(act.getVuelosOperados()).thenReturn(48L);
        when(repository.obtenerKpisPeriodo(inicio, finExclusivo)).thenReturn(act);

        var ant = mock(ReporteResumen3DiasRepository.KpisResumen3DiasProjection.class);
        when(ant.getIngresosTotalesClp()).thenReturn(new BigDecimal("10000000"));
        when(ant.getOcupacionPromedioPct()).thenReturn(new BigDecimal("84.8"));
        when(ant.getCapacidadTotal()).thenReturn(2000L);
        when(ant.getPuntualidadOtpPct()).thenReturn(new BigDecimal("88.9"));
        when(ant.getPasajerosTransportados()).thenReturn(1000L);
        when(ant.getVuelosOperados()).thenReturn(40L);
        when(repository.obtenerKpisPeriodo(inicioAnt, inicio)).thenReturn(ant);

        var dia = mock(ReporteResumen3DiasRepository.DiaResumenProjection.class);
        when(dia.getFecha()).thenReturn(desde);
        when(dia.getIngresosClp()).thenReturn(new BigDecimal("4500000"));
        when(dia.getIngresoTarifasClp()).thenReturn(new BigDecimal("4000000"));
        when(dia.getIngresosExtrasClp()).thenReturn(new BigDecimal("500000"));
        when(dia.getPasajeros()).thenReturn(500L);
        when(dia.getOcupacionPct()).thenReturn(new BigDecimal("88.1"));
        when(dia.getVuelosTotales()).thenReturn(16L);
        when(dia.getVuelosEnHora()).thenReturn(14L);
        when(dia.getVuelosRetrasados()).thenReturn(2L);
        when(dia.getVuelosProgramados()).thenReturn(0L);
        when(dia.getVuelosEnCurso()).thenReturn(0L);
        when(dia.getPuntualidadOtpPct()).thenReturn(new BigDecimal("87.5"));
        when(dia.getRetrasoPromedioMin()).thenReturn(new BigDecimal("13.0"));
        when(dia.getTransaccionesExitosas()).thenReturn(298L);
        when(dia.getObservacion()).thenReturn("Mantenimiento Técnico");
        when(repository.obtenerResumenPorDia(desde, hasta, inicio, finExclusivo)).thenReturn(List.of(dia));
        when(repository.obtenerFechaMinimaDisponible()).thenReturn(LocalDate.of(2026, 10, 15));

        ReporteResumen3DiasResponse resp = service.obtener(desde, hasta);

        assertThat(resp.fechaMinimaDisponible()).isEqualTo(LocalDate.of(2026, 10, 15));
        assertThat(resp.kpis().ingresosTotalesClp()).isEqualByComparingTo("12000000");
        assertThat(resp.kpis().deltaIngresosPct()).isEqualByComparingTo("20.0");
        assertThat(resp.kpis().deltaOcupacionPct()).isEqualByComparingTo("1.4");
        assertThat(resp.kpis().deltaPuntualidadOtpPct()).isEqualByComparingTo("2.1");
        assertThat(resp.kpis().deltaPasajerosPct()).isEqualByComparingTo("50.0");
        assertThat(resp.kpis().deltaVuelosPct()).isEqualByComparingTo("20.0");
        assertThat(resp.dias()).hasSize(1);
        assertThat(resp.dias().get(0).observacion()).isEqualTo("Mantenimiento Técnico");
    }

    @Test
    void obtener_cuandoPeriodoAnteriorSinDatos_retornaDeltasEnNull() {
        LocalDate desde = LocalDate.of(2026, 12, 29);
        LocalDate hasta = LocalDate.of(2026, 12, 31);
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();
        LocalDateTime inicioAnt = LocalDate.of(2026, 12, 26).atStartOfDay();

        var act = mock(ReporteResumen3DiasRepository.KpisResumen3DiasProjection.class);
        when(act.getIngresosTotalesClp()).thenReturn(new BigDecimal("1000000"));
        when(act.getOcupacionPromedioPct()).thenReturn(new BigDecimal("50.0"));
        when(act.getPuntualidadOtpPct()).thenReturn(new BigDecimal("80.0"));
        when(act.getPasajerosTransportados()).thenReturn(50L);
        when(act.getVuelosOperados()).thenReturn(4L);
        when(repository.obtenerKpisPeriodo(inicio, finExclusivo)).thenReturn(act);

        var ant = mock(ReporteResumen3DiasRepository.KpisResumen3DiasProjection.class);
        when(ant.getIngresosTotalesClp()).thenReturn(BigDecimal.ZERO);
        when(ant.getOcupacionPromedioPct()).thenReturn(BigDecimal.ZERO);
        when(ant.getCapacidadTotal()).thenReturn(0L);
        when(ant.getPuntualidadOtpPct()).thenReturn(BigDecimal.ZERO);
        when(ant.getPasajerosTransportados()).thenReturn(0L);
        when(ant.getVuelosOperados()).thenReturn(0L);
        when(repository.obtenerKpisPeriodo(inicioAnt, inicio)).thenReturn(ant);

        when(repository.obtenerResumenPorDia(desde, hasta, inicio, finExclusivo)).thenReturn(List.of());

        ReporteResumen3DiasResponse resp = service.obtener(desde, hasta);

        assertThat(resp.kpis().deltaIngresosPct()).isNull();
        assertThat(resp.kpis().deltaOcupacionPct()).isNull();
        assertThat(resp.kpis().deltaPuntualidadOtpPct()).isNull();
        assertThat(resp.kpis().deltaPasajerosPct()).isNull();
        assertThat(resp.kpis().deltaVuelosPct()).isNull();
        assertThat(resp.dias()).isEmpty();
    }

    @Test
    void obtener_cuandoRangoInvalido_lanzaReglaNegocioException() {
        assertThatThrownBy(() -> service.obtener(
                LocalDate.of(2026, 12, 31),
                LocalDate.of(2026, 12, 29)))
                .isInstanceOf(ReglaNegocioException.class);

        verifyNoInteractions(repository);
    }

    @Test
    void obtener_cuandoHastaEsFuturo_recortaInternamenteAHoy() {
        LocalDate hoy = LocalDate.now(RangoFechasReportes.ZONA_CHILE);
        LocalDate desde = hoy.minusDays(2);
        LocalDate hastaFuturo = hoy.plusDays(15);

        when(repository.obtenerFechaMinimaDisponible()).thenReturn(LocalDate.of(2026, 10, 15));

        ReporteResumen3DiasResponse resp = service.obtener(desde, hastaFuturo);

        assertThat(resp.desde()).isEqualTo(desde);
        assertThat(resp.hasta()).isEqualTo(hoy);
        assertThat(resp.fechaMinimaDisponible()).isEqualTo(LocalDate.of(2026, 10, 15));
    }

    @Test
    void obtener_cuandoDesdeEsFuturo_lanzaReglaNegocioException() {
        LocalDate hoy = LocalDate.now(RangoFechasReportes.ZONA_CHILE);
        assertThatThrownBy(() -> service.obtener(hoy.plusDays(1), hoy.plusDays(3)))
                .isInstanceOf(ReglaNegocioException.class);

        verifyNoInteractions(repository);
    }
}
