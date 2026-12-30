package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteOperacionalRequest;
import com.banduairlines.dto.reportes.ReporteOperacionalResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.enums.ClaseCabina;
import com.banduairlines.repository.ReporteOperacionalRepository;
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
class ReporteOperacionalServiceImplTest {

    @Mock
    private ReporteOperacionalRepository repository;

    @InjectMocks
    private ReporteOperacionalServiceImpl service;

    @Test
    void obtener_calculaKpisComparativosYSeccionesCompletas() {
        LocalDate desde = LocalDate.of(2026, 5, 16);
        LocalDate hasta = LocalDate.of(2026, 6, 15);
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();

        // El periodo es de 31 días: el periodo anterior es 2026-04-15 .. 2026-05-15
        LocalDateTime inicioAnt = LocalDate.of(2026, 4, 15).atStartOfDay();

        var kpiActual = mock(ReporteOperacionalRepository.KpiOperacionalProjection.class);
        when(kpiActual.getPuntualidadOtpPct()).thenReturn(new BigDecimal("89.2"));
        when(kpiActual.getOcupacionPct()).thenReturn(new BigDecimal("84.6"));
        when(kpiActual.getVuelosOperados()).thenReturn(494L);
        when(kpiActual.getPasajerosTransportados()).thenReturn(14820L);
        when(repository.obtenerKpis(inicio, finExclusivo, 2L, "ECONOMY")).thenReturn(kpiActual);

        var kpiAnterior = mock(ReporteOperacionalRepository.KpiOperacionalProjection.class);
        when(kpiAnterior.getPuntualidadOtpPct()).thenReturn(new BigDecimal("87.7"));
        when(kpiAnterior.getOcupacionPct()).thenReturn(new BigDecimal("82.2"));
        when(kpiAnterior.getVuelosOperados()).thenReturn(400L);
        when(kpiAnterior.getPasajerosTransportados()).thenReturn(10000L);
        when(repository.obtenerKpis(inicioAnt, inicio, 2L, "ECONOMY")).thenReturn(kpiAnterior);

        var activa = mock(ReporteOperacionalRepository.FlotaEstadoProjection.class);
        when(activa.getEstado()).thenReturn("ACTIVA");
        when(activa.getCantidad()).thenReturn(14L);
        var mant = mock(ReporteOperacionalRepository.FlotaEstadoProjection.class);
        when(mant.getEstado()).thenReturn("MANTENIMIENTO");
        when(mant.getCantidad()).thenReturn(2L);
        when(repository.obtenerEstadoFlota()).thenReturn(List.of(activa, mant));

        var evo = mock(ReporteOperacionalRepository.EvolucionDiariaProjection.class);
        when(evo.getFecha()).thenReturn(LocalDate.of(2026, 6, 4));
        when(evo.getPuntualidadOtpPct()).thenReturn(new BigDecimal("89.2"));
        when(evo.getRetrasoPromedioMin()).thenReturn(new BigDecimal("12.0"));
        when(evo.getVuelosOperados()).thenReturn(16L);
        when(evo.getPasajeros()).thenReturn(500L);
        when(repository.obtenerEvolucionDiaria(inicio, finExclusivo, 2L, "ECONOMY")).thenReturn(List.of(evo));

        var estAterrizado = mock(ReporteOperacionalRepository.EstadoVueloProjection.class);
        when(estAterrizado.getEstado()).thenReturn("ATERRIZADO");
        when(estAterrizado.getCantidad()).thenReturn(80L);
        var estRetrasado = mock(ReporteOperacionalRepository.EstadoVueloProjection.class);
        when(estRetrasado.getEstado()).thenReturn("RETRASADO");
        when(estRetrasado.getCantidad()).thenReturn(20L);
        when(repository.obtenerDesgloseEstados(inicio, finExclusivo, 2L))
                .thenReturn(List.of(estAterrizado, estRetrasado));

        var ruta = mock(ReporteOperacionalRepository.RutaOperacionalProjection.class);
        when(ruta.getRutaId()).thenReturn(2L);
        when(ruta.getRutaIata()).thenReturn("SCL → ANF");
        when(ruta.getOrigenDestino()).thenReturn("Santiago → Antofagasta");
        when(ruta.getVuelos()).thenReturn(124L);
        when(ruta.getOcupacionPct()).thenReturn(new BigDecimal("88.4"));
        when(ruta.getPasajeros()).thenReturn(3420L);
        when(ruta.getPuntualidadOtpPct()).thenReturn(new BigDecimal("91.2"));
        when(ruta.getRetrasoPromedioMin()).thenReturn(new BigDecimal("8.0"));
        when(repository.obtenerRendimientoPorRuta(inicio, finExclusivo, 2L, "ECONOMY"))
                .thenReturn(List.of(ruta));

        var motivo = mock(ReporteOperacionalRepository.MotivoRetrasoProjection.class);
        when(motivo.getMotivo()).thenReturn("Mantenimiento Técnico");
        when(motivo.getMinutosAcumulados()).thenReturn(420L);
        when(motivo.getCantidadEventos()).thenReturn(12L);
        when(repository.obtenerMotivosRetraso(inicio, finExclusivo, 2L)).thenReturn(List.of(motivo));

        var evManual = mock(ReporteOperacionalRepository.EventoOrigenProjection.class);
        when(evManual.getOrigen()).thenReturn("MANUAL");
        when(evManual.getCantidad()).thenReturn(34L);
        var evSistema = mock(ReporteOperacionalRepository.EventoOrigenProjection.class);
        when(evSistema.getOrigen()).thenReturn("SISTEMA");
        when(evSistema.getCantidad()).thenReturn(460L);
        when(repository.obtenerResumenEventosCambioEstado(inicio, finExclusivo, 2L))
                .thenReturn(List.of(evManual, evSistema));

        ReporteOperacionalResponse resp = service.obtener(
                new FiltroReporteOperacionalRequest(desde, hasta, 2L, ClaseCabina.ECONOMY));

        assertThat(resp.kpis().puntualidadOtpPct()).isEqualByComparingTo("89.2");
        assertThat(resp.kpis().deltaPuntualidadOtpPct()).isEqualByComparingTo("1.5");
        assertThat(resp.kpis().ocupacionPct()).isEqualByComparingTo("84.6");
        assertThat(resp.kpis().deltaOcupacionPct()).isEqualByComparingTo("2.4");
        assertThat(resp.kpis().vuelosOperados()).isEqualTo(494L);
        assertThat(resp.kpis().deltaVuelosPct()).isEqualByComparingTo("23.5");
        assertThat(resp.kpis().pasajerosTransportados()).isEqualTo(14820L);
        assertThat(resp.kpis().deltaPasajerosPct()).isEqualByComparingTo("48.2");
        assertThat(resp.kpis().flota().activas()).isEqualTo(14L);
        assertThat(resp.kpis().flota().mantenimiento()).isEqualTo(2L);
        assertThat(resp.kpis().flota().total()).isEqualTo(16L);

        assertThat(resp.evolucionDiaria()).hasSize(1);
        assertThat(resp.desgloseEstados().get(0).estado()).isEqualTo("ATERRIZADO");
        assertThat(resp.desgloseEstados().get(0).porcentaje()).isEqualByComparingTo("80.0");
        assertThat(resp.rendimientoPorRuta()).hasSize(1);
        assertThat(resp.motivosRetraso()).hasSize(1);
        assertThat(resp.eventosCambioEstado().cambiosManuales()).isEqualTo(34L);
        assertThat(resp.eventosCambioEstado().cambiosSistema()).isEqualTo(460L);
        assertThat(resp.eventosCambioEstado().totalEventos()).isEqualTo(494L);
    }

    @Test
    void obtener_cuandoPeriodoAnteriorSinVuelos_retornaDeltasEnNull() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 30);
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();
        LocalDateTime inicioAnt = LocalDate.of(2026, 11, 1).atStartOfDay();

        var kpiActual = mock(ReporteOperacionalRepository.KpiOperacionalProjection.class);
        when(kpiActual.getPuntualidadOtpPct()).thenReturn(new BigDecimal("83.2"));
        when(kpiActual.getOcupacionPct()).thenReturn(new BigDecimal("3.6"));
        when(kpiActual.getVuelosOperados()).thenReturn(113L);
        when(kpiActual.getPasajerosTransportados()).thenReturn(346L);
        when(repository.obtenerKpis(inicio, finExclusivo, null, null)).thenReturn(kpiActual);

        var kpiAnterior = mock(ReporteOperacionalRepository.KpiOperacionalProjection.class);
        when(kpiAnterior.getPuntualidadOtpPct()).thenReturn(BigDecimal.ZERO);
        when(kpiAnterior.getOcupacionPct()).thenReturn(BigDecimal.ZERO);
        when(kpiAnterior.getVuelosOperados()).thenReturn(0L);
        when(kpiAnterior.getPasajerosTransportados()).thenReturn(0L);
        when(repository.obtenerKpis(inicioAnt, inicio, null, null)).thenReturn(kpiAnterior);

        when(repository.obtenerEstadoFlota()).thenReturn(List.of());
        when(repository.obtenerEvolucionDiaria(inicio, finExclusivo, null, null)).thenReturn(List.of());
        when(repository.obtenerDesgloseEstados(inicio, finExclusivo, null)).thenReturn(List.of());
        when(repository.obtenerRendimientoPorRuta(inicio, finExclusivo, null, null)).thenReturn(List.of());
        when(repository.obtenerMotivosRetraso(inicio, finExclusivo, null)).thenReturn(List.of());
        when(repository.obtenerResumenEventosCambioEstado(inicio, finExclusivo, null)).thenReturn(List.of());

        ReporteOperacionalResponse resp = service.obtener(
                new FiltroReporteOperacionalRequest(desde, hasta, null, null));

        assertThat(resp.kpis().deltaPuntualidadOtpPct()).isNull();
        assertThat(resp.kpis().deltaOcupacionPct()).isNull();
        assertThat(resp.kpis().deltaVuelosPct()).isNull();
        assertThat(resp.kpis().deltaPasajerosPct()).isNull();
    }

    @Test
    void obtener_cuandoRangoInvalido_lanzaReglaNegocioException() {
        var filtro = new FiltroReporteOperacionalRequest(
                LocalDate.of(2026, 6, 16),
                LocalDate.of(2026, 5, 16),
                null,
                null);

        assertThatThrownBy(() -> service.obtener(filtro))
                .isInstanceOf(ReglaNegocioException.class);

        verifyNoInteractions(repository);
    }
}
