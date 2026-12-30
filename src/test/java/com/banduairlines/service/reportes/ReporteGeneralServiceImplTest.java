package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.ReporteGeneralResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.repository.ReporteGeneralRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReporteGeneralServiceImplTest {

    @Mock
    private ReporteGeneralRepository repository;

    @InjectMocks
    private ReporteGeneralServiceImpl service;

    @Test
    void obtener_consolidaMetricasYCompletaEstadosDeFlota() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 31);
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();

        var kpiVentas = mock(ReporteGeneralRepository.KpiVentasProjection.class);
        when(kpiVentas.getIngresosTotales()).thenReturn(new BigDecimal("1248540000"));
        when(kpiVentas.getBoletosVendidos()).thenReturn(14820L);
        when(kpiVentas.getIngresosExtras()).thenReturn(new BigDecimal("184210000"));
        when(repository.obtenerKpisVentas(inicio, finExclusivo)).thenReturn(kpiVentas);

        var kpiOp = mock(ReporteGeneralRepository.KpiOperacionProjection.class);
        when(kpiOp.getLoadFactorPct()).thenReturn(new BigDecimal("84.6"));
        when(kpiOp.getPuntualidadOtpPct()).thenReturn(new BigDecimal("89.2"));
        when(repository.obtenerKpisOperacion(inicio, finExclusivo)).thenReturn(kpiOp);

        var evo = mock(ReporteGeneralRepository.EvolucionDiariaProjection.class);
        when(evo.getFecha()).thenReturn(LocalDate.of(2026, 12, 1));
        when(evo.getIngresosClp()).thenReturn(new BigDecimal("48500000"));
        when(evo.getBoletosVendidos()).thenReturn(520L);
        when(repository.obtenerEvolucionDiaria(inicio, finExclusivo)).thenReturn(List.of(evo));

        var pack = mock(ReporteGeneralRepository.IngresoPackProjection.class);
        when(pack.getPack()).thenReturn("Promo");
        when(pack.getClaseCabina()).thenReturn("ECONOMY");
        when(pack.getBoletos()).thenReturn(100L);
        when(pack.getIngresosClp()).thenReturn(new BigDecimal("148640000"));
        when(repository.obtenerIngresosPorPack(inicio, finExclusivo)).thenReturn(List.of(pack));

        var ruta = mock(ReporteGeneralRepository.TopRutaProjection.class);
        when(ruta.getRutaIata()).thenReturn("SCL → ANF");
        when(ruta.getOrigenDestino()).thenReturn("Santiago → Antofagasta");
        when(ruta.getVuelosOperados()).thenReturn(124L);
        when(ruta.getPasajeros()).thenReturn(1400L);
        when(ruta.getOcupacionPct()).thenReturn(new BigDecimal("88.4"));
        when(ruta.getPuntualidadPct()).thenReturn(new BigDecimal("92.0"));
        when(ruta.getIngresosTotales()).thenReturn(new BigDecimal("312450000"));
        when(repository.obtenerTopRutas(inicio, finExclusivo)).thenReturn(List.of(ruta));

        var extra = mock(ReporteGeneralRepository.ExtraMetricaProjection.class);
        when(extra.getTipo()).thenReturn("EQUIPAJE_BODEGA");
        when(extra.getUnidades()).thenReturn(400L);
        when(extra.getIngresosClp()).thenReturn(new BigDecimal("84500000"));
        when(repository.obtenerIngresosExtras(inicio, finExclusivo)).thenReturn(List.of(extra));

        var activa = mock(ReporteGeneralRepository.EstadoFlotaProjection.class);
        when(activa.getEstado()).thenReturn("ACTIVA");
        when(activa.getCantidad()).thenReturn(14L);
        var mant = mock(ReporteGeneralRepository.EstadoFlotaProjection.class);
        when(mant.getEstado()).thenReturn("MANTENIMIENTO");
        when(mant.getCantidad()).thenReturn(2L);
        when(repository.obtenerEstadoFlota()).thenReturn(List.of(activa, mant));

        ReporteGeneralResponse resp = service.obtener(desde, hasta);

        assertThat(resp.kpis().ingresosTotales()).isEqualByComparingTo("1248540000");
        assertThat(resp.kpis().boletosVendidos()).isEqualTo(14820L);
        assertThat(resp.kpis().loadFactorPct()).isEqualByComparingTo("84.6");
        assertThat(resp.evolucionDiaria()).hasSize(1);
        assertThat(resp.ingresosPorPack()).hasSize(1);
        assertThat(resp.topRutas()).hasSize(1);
        assertThat(resp.extras()).hasSize(1);
        assertThat(resp.estadoFlota())
                .containsEntry("ACTIVA", 14L)
                .containsEntry("MANTENIMIENTO", 2L)
                .containsEntry("RETIRADA", 0L);

        verify(repository).obtenerKpisVentas(inicio, finExclusivo);
        verify(repository).obtenerKpisOperacion(inicio, finExclusivo);
    }

    @Test
    void obtener_cuandoRangoInvertido_lanzaReglaNegocioException() {
        assertThatThrownBy(() -> service.obtener(
                LocalDate.of(2026, 12, 31),
                LocalDate.of(2026, 12, 1)))
                .isInstanceOf(ReglaNegocioException.class);

        verifyNoInteractions(repository);
    }
}
