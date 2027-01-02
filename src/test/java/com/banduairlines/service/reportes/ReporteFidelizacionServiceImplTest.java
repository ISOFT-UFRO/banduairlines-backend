package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteFidelizacionRequest;
import com.banduairlines.dto.reportes.ReporteFidelizacionResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.enums.Nivel;
import com.banduairlines.repository.ReporteFidelizacionRepository;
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
class ReporteFidelizacionServiceImplTest {

    @Mock
    private ReporteFidelizacionRepository repository;

    @InjectMocks
    private ReporteFidelizacionServiceImpl service;

    @Test
    void obtener_consolidaKpisDeltasPromocionesYMillas() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 30);
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();
        LocalDateTime inicioAnt = LocalDate.of(2026, 11, 1).atStartOfDay();

        var socAct = mock(ReporteFidelizacionRepository.KpiSociosProjection.class);
        when(socAct.getNuevosSocios()).thenReturn(120L);
        when(socAct.getSociosActivosTotales()).thenReturn(1100L);
        when(repository.obtenerKpisSocios(inicio, finExclusivo, "ORO")).thenReturn(socAct);

        var socAnt = mock(ReporteFidelizacionRepository.KpiSociosProjection.class);
        when(socAnt.getNuevosSocios()).thenReturn(100L);
        when(socAnt.getSociosActivosTotales()).thenReturn(1000L);
        when(repository.obtenerKpisSocios(inicioAnt, inicio, "ORO")).thenReturn(socAnt);

        var milAct = mock(ReporteFidelizacionRepository.KpiMillasProjection.class);
        when(milAct.getMillasAcumuladas()).thenReturn(220000L);
        when(milAct.getMillasCanjeadas()).thenReturn(60000L);
        when(milAct.getVuelosPagadosConMillas()).thenReturn(15L);
        when(repository.obtenerKpisMillas(inicio, finExclusivo, "ORO", 1L)).thenReturn(milAct);

        var milAnt = mock(ReporteFidelizacionRepository.KpiMillasProjection.class);
        when(milAnt.getMillasAcumuladas()).thenReturn(200000L);
        when(milAnt.getMillasCanjeadas()).thenReturn(50000L);
        when(repository.obtenerKpisMillas(inicioAnt, inicio, "ORO", 1L)).thenReturn(milAnt);

        var proAct = mock(ReporteFidelizacionRepository.KpiPromocionesProjection.class);
        when(proAct.getCuponesPromocionalesUsados()).thenReturn(44L);
        when(proAct.getTotalDescuentoClp()).thenReturn(new BigDecimal("440000"));
        when(repository.obtenerKpisPromociones(inicio, finExclusivo, "ORO", 1L)).thenReturn(proAct);

        var proAnt = mock(ReporteFidelizacionRepository.KpiPromocionesProjection.class);
        when(proAnt.getCuponesPromocionalesUsados()).thenReturn(40L);
        when(repository.obtenerKpisPromociones(inicioAnt, inicio, "ORO", 1L)).thenReturn(proAnt);

        var evo = mock(ReporteFidelizacionRepository.EvolucionDiariaFidelizacionProjection.class);
        when(evo.getFecha()).thenReturn(LocalDate.of(2026, 12, 1));
        when(evo.getMillasAcumuladas()).thenReturn(10000L);
        when(evo.getMillasCanjeadas()).thenReturn(2000L);
        when(evo.getNuevosSocios()).thenReturn(5L);
        when(evo.getUsosCupones()).thenReturn(3L);
        when(repository.obtenerEvolucionDiaria(inicio, finExclusivo, "ORO", 1L)).thenReturn(List.of(evo));

        var nBasico = mock(ReporteFidelizacionRepository.SocioNivelProjection.class);
        when(nBasico.getNivel()).thenReturn("BASICO");
        when(nBasico.getCantidadSocios()).thenReturn(600L);
        var nPlata = mock(ReporteFidelizacionRepository.SocioNivelProjection.class);
        when(nPlata.getNivel()).thenReturn("PLATA");
        when(nPlata.getCantidadSocios()).thenReturn(300L);
        var nOro = mock(ReporteFidelizacionRepository.SocioNivelProjection.class);
        when(nOro.getNivel()).thenReturn("ORO");
        when(nOro.getCantidadSocios()).thenReturn(100L);
        when(repository.obtenerSociosPorNivel(finExclusivo, "ORO"))
                .thenReturn(List.of(nBasico, nPlata, nOro));

        var promo = mock(ReporteFidelizacionRepository.EfectividadPromocionProjection.class);
        when(promo.getCodigo()).thenReturn("BANDU2026");
        when(promo.getTipoDescuento()).thenReturn("PORCENTAJE");
        when(promo.getValor()).thenReturn(new BigDecimal("15"));
        when(promo.getUsosActuales()).thenReturn(44L);
        when(promo.getUsosMaximos()).thenReturn(500);
        when(promo.getTotalDescontadoClp()).thenReturn(new BigDecimal("440000"));
        when(promo.getIngresoGeneradoClp()).thenReturn(new BigDecimal("2500000"));
        when(repository.obtenerEfectividadPromociones(inicio, finExclusivo, "ORO", 1L))
                .thenReturn(List.of(promo));

        var movAcum = mock(ReporteFidelizacionRepository.MovimientoTipoProjection.class);
        when(movAcum.getTipo()).thenReturn("ACUMULACION");
        when(movAcum.getMillas()).thenReturn(220000L);
        var movCanje = mock(ReporteFidelizacionRepository.MovimientoTipoProjection.class);
        when(movCanje.getTipo()).thenReturn("CANJE");
        when(movCanje.getMillas()).thenReturn(60000L);
        when(repository.obtenerMovimientosMillasPorTipo(inicio, finExclusivo, "ORO", 1L))
                .thenReturn(List.of(movAcum, movCanje));

        var bolSocio = mock(ReporteFidelizacionRepository.BoletosSocioProjection.class);
        when(bolSocio.getBoletosConSocio()).thenReturn(30L);
        when(bolSocio.getTotalBoletos()).thenReturn(200L);
        when(repository.obtenerBoletosConSocio(inicio, finExclusivo, "ORO", 1L)).thenReturn(bolSocio);

        ReporteFidelizacionResponse resp = service.obtener(
                new FiltroReporteFidelizacionRequest(desde, hasta, Nivel.ORO, 1L));

        assertThat(resp.kpis().nuevosSocios()).isEqualTo(120L);
        assertThat(resp.kpis().deltaNuevosSociosPct()).isEqualByComparingTo("20.0");
        assertThat(resp.kpis().sociosActivosTotales()).isEqualTo(1100L);
        assertThat(resp.kpis().deltaSociosActivosPct()).isEqualByComparingTo("10.0");
        assertThat(resp.kpis().millasAcumuladas()).isEqualTo(220000L);
        assertThat(resp.kpis().deltaMillasAcumuladasPct()).isEqualByComparingTo("10.0");
        assertThat(resp.kpis().millasCanjeadas()).isEqualTo(60000L);
        assertThat(resp.kpis().deltaMillasCanjeadasPct()).isEqualByComparingTo("20.0");
        assertThat(resp.kpis().cuponesPromocionalesUsados()).isEqualTo(44L);
        assertThat(resp.kpis().deltaCuponesUsadosPct()).isEqualByComparingTo("10.0");
        assertThat(resp.kpis().totalDescuentoClp()).isEqualByComparingTo("440000");

        assertThat(resp.sociosPorNivel()).hasSize(3);
        assertThat(resp.sociosPorNivel().get(0).porcentaje()).isEqualByComparingTo("60.0");
        assertThat(resp.movimientosMillasPorTipo()).hasSize(4);
        assertThat(resp.movimientosMillasPorTipo().get(0).nombre()).isEqualTo("Acumulación por Vuelo");
        assertThat(resp.beneficiosPrograma().vuelosPagadosConMillas()).isEqualTo(15L);
        assertThat(resp.beneficiosPrograma().porcentajeBoletosConSocio()).isEqualByComparingTo("15.0");
    }

    @Test
    void obtener_cuandoPeriodoAnteriorSinDatos_retornaDeltasEnNullYListasVacias() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 30);
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();
        LocalDateTime inicioAnt = LocalDate.of(2026, 11, 1).atStartOfDay();

        var ceroSoc = mock(ReporteFidelizacionRepository.KpiSociosProjection.class);
        when(ceroSoc.getNuevosSocios()).thenReturn(0L);
        when(ceroSoc.getSociosActivosTotales()).thenReturn(0L);
        when(repository.obtenerKpisSocios(inicio, finExclusivo, null)).thenReturn(ceroSoc);
        when(repository.obtenerKpisSocios(inicioAnt, inicio, null)).thenReturn(ceroSoc);

        var ceroMil = mock(ReporteFidelizacionRepository.KpiMillasProjection.class);
        when(ceroMil.getMillasAcumuladas()).thenReturn(0L);
        when(ceroMil.getMillasCanjeadas()).thenReturn(0L);
        when(ceroMil.getVuelosPagadosConMillas()).thenReturn(0L);
        when(repository.obtenerKpisMillas(inicio, finExclusivo, null, null)).thenReturn(ceroMil);
        when(repository.obtenerKpisMillas(inicioAnt, inicio, null, null)).thenReturn(ceroMil);

        var ceroPro = mock(ReporteFidelizacionRepository.KpiPromocionesProjection.class);
        when(ceroPro.getCuponesPromocionalesUsados()).thenReturn(0L);
        when(ceroPro.getTotalDescuentoClp()).thenReturn(BigDecimal.ZERO);
        when(repository.obtenerKpisPromociones(inicio, finExclusivo, null, null)).thenReturn(ceroPro);
        when(repository.obtenerKpisPromociones(inicioAnt, inicio, null, null)).thenReturn(ceroPro);

        when(repository.obtenerEvolucionDiaria(inicio, finExclusivo, null, null)).thenReturn(List.of());
        when(repository.obtenerSociosPorNivel(finExclusivo, null)).thenReturn(List.of());
        when(repository.obtenerEfectividadPromociones(inicio, finExclusivo, null, null)).thenReturn(List.of());
        when(repository.obtenerMovimientosMillasPorTipo(inicio, finExclusivo, null, null)).thenReturn(List.of());

        var bolZero = mock(ReporteFidelizacionRepository.BoletosSocioProjection.class);
        when(bolZero.getBoletosConSocio()).thenReturn(0L);
        when(bolZero.getTotalBoletos()).thenReturn(0L);
        when(repository.obtenerBoletosConSocio(inicio, finExclusivo, null, null)).thenReturn(bolZero);

        ReporteFidelizacionResponse resp = service.obtener(
                new FiltroReporteFidelizacionRequest(desde, hasta, null, null));

        assertThat(resp.kpis().deltaNuevosSociosPct()).isNull();
        assertThat(resp.kpis().deltaSociosActivosPct()).isNull();
        assertThat(resp.kpis().deltaMillasAcumuladasPct()).isNull();
        assertThat(resp.kpis().deltaMillasCanjeadasPct()).isNull();
        assertThat(resp.kpis().deltaCuponesUsadosPct()).isNull();
        assertThat(resp.evolucionDiaria()).isEmpty();
        assertThat(resp.efectividadPromociones()).isEmpty();
    }

    @Test
    void obtener_cuandoRangoInvalido_lanzaReglaNegocioException() {
        var filtro = new FiltroReporteFidelizacionRequest(
                LocalDate.of(2026, 12, 30),
                LocalDate.of(2026, 12, 1),
                null,
                null);

        assertThatThrownBy(() -> service.obtener(filtro))
                .isInstanceOf(ReglaNegocioException.class);

        verifyNoInteractions(repository);
    }
}
