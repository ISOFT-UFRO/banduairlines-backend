package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteComercialRequest;
import com.banduairlines.dto.reportes.ReporteComercialResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.repository.ReporteComercialRepository;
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
class ReporteComercialServiceImplTest {

    @Mock
    private ReporteComercialRepository repository;

    @InjectMocks
    private ReporteComercialServiceImpl service;

    @Test
    void obtener_consolidaKpisDeltasYSeccionesComerciales() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 30);
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();
        LocalDateTime inicioAnt = LocalDate.of(2026, 11, 1).atStartOfDay();

        var ventasActual = mock(ReporteComercialRepository.KpiVentasComercialProjection.class);
        when(ventasActual.getIngresosTotalesClp()).thenReturn(new BigDecimal("1200000"));
        when(ventasActual.getBoletosVendidos()).thenReturn(12L);
        when(ventasActual.getIngresosExtrasClp()).thenReturn(new BigDecimal("180000"));
        when(ventasActual.getBoletosConExtras()).thenReturn(6L);
        when(repository.obtenerKpisVentas(inicio, finExclusivo, 2L, 1L)).thenReturn(ventasActual);

        var ventasAnt = mock(ReporteComercialRepository.KpiVentasComercialProjection.class);
        when(ventasAnt.getIngresosTotalesClp()).thenReturn(new BigDecimal("1000000"));
        when(ventasAnt.getBoletosVendidos()).thenReturn(10L);
        when(ventasAnt.getIngresosExtrasClp()).thenReturn(new BigDecimal("150000"));
        when(repository.obtenerKpisVentas(inicioAnt, inicio, 2L, 1L)).thenReturn(ventasAnt);

        var ocuActual = mock(ReporteComercialRepository.OcupacionComercialProjection.class);
        when(ocuActual.getOcupacionComercialPct()).thenReturn(new BigDecimal("84.6"));
        when(repository.obtenerOcupacionComercial(inicio, finExclusivo, 2L, 1L)).thenReturn(ocuActual);

        var ocuAnt = mock(ReporteComercialRepository.OcupacionComercialProjection.class);
        when(ocuAnt.getOcupacionComercialPct()).thenReturn(new BigDecimal("82.2"));
        when(ocuAnt.getCapacidadTotal()).thenReturn(1000L);
        when(repository.obtenerOcupacionComercial(inicioAnt, inicio, 2L, 1L)).thenReturn(ocuAnt);

        var evo = mock(ReporteComercialRepository.EvolucionDiariaComercialProjection.class);
        when(evo.getFecha()).thenReturn(LocalDate.of(2026, 12, 1));
        when(evo.getIngresosClp()).thenReturn(new BigDecimal("1200000"));
        when(evo.getBoletosVendidos()).thenReturn(12L);
        when(repository.obtenerEvolucionDiaria(inicio, finExclusivo, 2L, 1L)).thenReturn(List.of(evo));

        var pack = mock(ReporteComercialRepository.VentaPackCabinaProjection.class);
        when(pack.getEtiqueta()).thenReturn("Light / Economy");
        when(pack.getCantidadBoletos()).thenReturn(12L);
        when(pack.getIngresosClp()).thenReturn(new BigDecimal("1200000"));
        when(repository.obtenerVentasPorPackYCabina(inicio, finExclusivo, 2L, 1L)).thenReturn(List.of(pack));

        var ruta = mock(ReporteComercialRepository.RutaRentableProjection.class);
        when(ruta.getRutaId()).thenReturn(2L);
        when(ruta.getRutaIata()).thenReturn("SCL → ANF");
        when(ruta.getOrigenDestino()).thenReturn("Santiago → Antofagasta");
        when(ruta.getBoletosVendidos()).thenReturn(12L);
        when(ruta.getOcupacionPct()).thenReturn(new BigDecimal("84.6"));
        when(ruta.getIngresoTarifasClp()).thenReturn(new BigDecimal("1020000"));
        when(ruta.getIngresoExtrasClp()).thenReturn(new BigDecimal("180000"));
        when(ruta.getTotalRecaudadoClp()).thenReturn(new BigDecimal("1200000"));
        when(repository.obtenerRutasRentables(inicio, finExclusivo, 2L, 1L)).thenReturn(List.of(ruta));

        var extra = mock(ReporteComercialRepository.IngresoExtraComercialProjection.class);
        when(extra.getTipo()).thenReturn("EQUIPAJE_BODEGA");
        when(extra.getNombre()).thenReturn("Maleta en bodega 23 kg");
        when(extra.getIngresosClp()).thenReturn(new BigDecimal("180000"));
        when(extra.getCantidad()).thenReturn(6L);
        when(repository.obtenerIngresosPorExtras(inicio, finExclusivo, 2L, 1L)).thenReturn(List.of(extra));

        ReporteComercialResponse resp = service.obtener(
                new FiltroReporteComercialRequest(desde, hasta, 2L, 1L));

        assertThat(resp.kpis().ingresosTotalesClp()).isEqualByComparingTo("1200000");
        assertThat(resp.kpis().deltaIngresosPct()).isEqualByComparingTo("20.0");
        assertThat(resp.kpis().boletosVendidos()).isEqualTo(12L);
        assertThat(resp.kpis().deltaBoletosPct()).isEqualByComparingTo("20.0");
        assertThat(resp.kpis().ticketPromedioClp()).isEqualByComparingTo("100000");
        assertThat(resp.kpis().deltaTicketPromedioPct()).isEqualByComparingTo("0.0");
        assertThat(resp.kpis().ingresosExtrasClp()).isEqualByComparingTo("180000");
        assertThat(resp.kpis().deltaExtrasPct()).isEqualByComparingTo("20.0");
        assertThat(resp.kpis().porcentajeExtrasSobreVentas()).isEqualByComparingTo("15.0");
        assertThat(resp.kpis().ocupacionComercialPct()).isEqualByComparingTo("84.6");
        assertThat(resp.kpis().deltaOcupacionPct()).isEqualByComparingTo("2.4");

        assertThat(resp.ventasPorPackYCabina()).hasSize(1);
        assertThat(resp.ventasPorPackYCabina().get(0).porcentaje()).isEqualByComparingTo("100.0");
        assertThat(resp.resumenComprasExtras().porcentajePasajerosConExtras()).isEqualByComparingTo("50.0");
        assertThat(resp.resumenComprasExtras().promedioExtrasPorBoletoClp()).isEqualByComparingTo("15000");
    }

    @Test
    void obtener_cuandoPeriodoAnteriorSinDatos_retornaDeltasEnNullYListasVacias() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 30);
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();
        LocalDateTime inicioAnt = LocalDate.of(2026, 11, 1).atStartOfDay();

        var ventasActual = mock(ReporteComercialRepository.KpiVentasComercialProjection.class);
        when(ventasActual.getIngresosTotalesClp()).thenReturn(new BigDecimal("500000"));
        when(ventasActual.getBoletosVendidos()).thenReturn(5L);
        when(ventasActual.getIngresosExtrasClp()).thenReturn(BigDecimal.ZERO);
        when(ventasActual.getBoletosConExtras()).thenReturn(0L);
        when(repository.obtenerKpisVentas(inicio, finExclusivo, null, null)).thenReturn(ventasActual);

        var ventasAnt = mock(ReporteComercialRepository.KpiVentasComercialProjection.class);
        when(ventasAnt.getIngresosTotalesClp()).thenReturn(BigDecimal.ZERO);
        when(ventasAnt.getBoletosVendidos()).thenReturn(0L);
        when(ventasAnt.getIngresosExtrasClp()).thenReturn(BigDecimal.ZERO);
        when(repository.obtenerKpisVentas(inicioAnt, inicio, null, null)).thenReturn(ventasAnt);

        var ocuActual = mock(ReporteComercialRepository.OcupacionComercialProjection.class);
        when(ocuActual.getOcupacionComercialPct()).thenReturn(new BigDecimal("50.0"));
        when(repository.obtenerOcupacionComercial(inicio, finExclusivo, null, null)).thenReturn(ocuActual);

        var ocuAnt = mock(ReporteComercialRepository.OcupacionComercialProjection.class);
        when(ocuAnt.getOcupacionComercialPct()).thenReturn(BigDecimal.ZERO);
        when(ocuAnt.getCapacidadTotal()).thenReturn(0L);
        when(repository.obtenerOcupacionComercial(inicioAnt, inicio, null, null)).thenReturn(ocuAnt);

        when(repository.obtenerEvolucionDiaria(inicio, finExclusivo, null, null)).thenReturn(List.of());
        when(repository.obtenerVentasPorPackYCabina(inicio, finExclusivo, null, null)).thenReturn(List.of());
        when(repository.obtenerRutasRentables(inicio, finExclusivo, null, null)).thenReturn(List.of());
        when(repository.obtenerIngresosPorExtras(inicio, finExclusivo, null, null)).thenReturn(List.of());

        ReporteComercialResponse resp = service.obtener(
                new FiltroReporteComercialRequest(desde, hasta, null, null));

        assertThat(resp.kpis().deltaIngresosPct()).isNull();
        assertThat(resp.kpis().deltaBoletosPct()).isNull();
        assertThat(resp.kpis().deltaTicketPromedioPct()).isNull();
        assertThat(resp.kpis().deltaExtrasPct()).isNull();
        assertThat(resp.kpis().deltaOcupacionPct()).isNull();
        assertThat(resp.evolucionDiaria()).isEmpty();
        assertThat(resp.ventasPorPackYCabina()).isEmpty();
        assertThat(resp.rutasRentables()).isEmpty();
        assertThat(resp.ingresosPorExtras()).isEmpty();
    }

    @Test
    void obtener_cuandoRangoInvalido_lanzaReglaNegocioException() {
        var filtro = new FiltroReporteComercialRequest(
                LocalDate.of(2026, 12, 30),
                LocalDate.of(2026, 12, 1),
                null,
                null);

        assertThatThrownBy(() -> service.obtener(filtro))
                .isInstanceOf(ReglaNegocioException.class);

        verifyNoInteractions(repository);
    }
}
