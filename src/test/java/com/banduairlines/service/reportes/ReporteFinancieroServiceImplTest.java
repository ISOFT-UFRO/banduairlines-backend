package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteFinancieroRequest;
import com.banduairlines.dto.reportes.ReporteFinancieroResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.enums.EstadoPago;
import com.banduairlines.repository.ReporteFinancieroRepository;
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
class ReporteFinancieroServiceImplTest {

    @Mock
    private ReporteFinancieroRepository repository;

    @InjectMocks
    private ReporteFinancieroServiceImpl service;

    @Test
    void obtener_consolidaKpisDeltasConciliacionYCupones() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 30);
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();
        LocalDateTime inicioAnt = LocalDate.of(2026, 11, 1).atStartOfDay();

        var kpiActual = mock(ReporteFinancieroRepository.KpiPagosProjection.class);
        when(kpiActual.getRecaudacionConfirmadaClp()).thenReturn(new BigDecimal("1200000"));
        when(kpiActual.getPagosProcesados()).thenReturn(110L);
        when(kpiActual.getTasaExitoPagoPct()).thenReturn(new BigDecimal("95.0"));
        when(repository.obtenerKpisPagos(inicio, finExclusivo, "FLOW", "PAGADO")).thenReturn(kpiActual);

        var kpiAnt = mock(ReporteFinancieroRepository.KpiPagosProjection.class);
        when(kpiAnt.getRecaudacionConfirmadaClp()).thenReturn(new BigDecimal("1000000"));
        when(kpiAnt.getPagosProcesados()).thenReturn(100L);
        when(kpiAnt.getTasaExitoPagoPct()).thenReturn(new BigDecimal("90.0"));
        when(repository.obtenerKpisPagos(inicioAnt, inicio, "FLOW", "PAGADO")).thenReturn(kpiAnt);

        var expActual = mock(ReporteFinancieroRepository.ReservasExpiradasProjection.class);
        when(expActual.getReservasExpiradas()).thenReturn(8L);
        when(expActual.getMontoExpiradoClp()).thenReturn(new BigDecimal("400000"));
        when(repository.obtenerReservasExpiradas(inicio, finExclusivo)).thenReturn(expActual);

        var expAnt = mock(ReporteFinancieroRepository.ReservasExpiradasProjection.class);
        when(expAnt.getReservasExpiradas()).thenReturn(10L);
        when(repository.obtenerReservasExpiradas(inicioAnt, inicio)).thenReturn(expAnt);

        var cupActual = mock(ReporteFinancieroRepository.CuponesResumenProjection.class);
        when(cupActual.getCuponesEmitidosCantidad()).thenReturn(10L);
        when(cupActual.getCuponesEmitidosClp()).thenReturn(new BigDecimal("500000"));
        when(cupActual.getCuponesUtilizadosCantidad()).thenReturn(6L);
        when(cupActual.getCuponesUtilizadosClp()).thenReturn(new BigDecimal("300000"));
        when(repository.obtenerResumenCupones(inicio, finExclusivo, "FLOW")).thenReturn(cupActual);

        var cupAnt = mock(ReporteFinancieroRepository.CuponesResumenProjection.class);
        when(cupAnt.getCuponesEmitidosClp()).thenReturn(new BigDecimal("400000"));
        when(repository.obtenerResumenCupones(inicioAnt, inicio, "FLOW")).thenReturn(cupAnt);

        when(repository.obtenerMontoReembolsosFlow(inicio, finExclusivo, "FLOW"))
                .thenReturn(new BigDecimal("100000"));
        when(repository.obtenerMontoReembolsosFlow(inicioAnt, inicio, "FLOW"))
                .thenReturn(new BigDecimal("100000"));

        var evo = mock(ReporteFinancieroRepository.EvolucionDiariaFinancieraProjection.class);
        when(evo.getFecha()).thenReturn(LocalDate.of(2026, 12, 1));
        when(evo.getConfirmadosClp()).thenReturn(new BigDecimal("1200000"));
        when(evo.getPendientesExpiradosClp()).thenReturn(new BigDecimal("50000"));
        when(evo.getRechazadosClp()).thenReturn(BigDecimal.ZERO);
        when(evo.getTransaccionesConfirmadas()).thenReturn(10L);
        when(evo.getTransaccionesTotales()).thenReturn(11L);
        when(evo.getReservasExpiradas()).thenReturn(1L);
        when(repository.obtenerEvolucionDiaria(inicio, finExclusivo, "FLOW", "PAGADO"))
                .thenReturn(List.of(evo));

        var medio = mock(ReporteFinancieroRepository.ParticipacionMedioPagoProjection.class);
        when(medio.getMedioPago()).thenReturn("WEBPAY");
        when(medio.getMontoClp()).thenReturn(new BigDecimal("1200000"));
        when(medio.getCantidad()).thenReturn(10L);
        when(repository.obtenerParticipacionMediosPago(inicio, finExclusivo, "FLOW", "PAGADO"))
                .thenReturn(List.of(medio));

        var tx = mock(ReporteFinancieroRepository.ConciliacionTransaccionProjection.class);
        when(tx.getFlowOrder()).thenReturn(2948102L);
        when(tx.getCodigoReserva()).thenReturn("CFG324");
        when(tx.getFechaHora()).thenReturn(LocalDateTime.of(2026, 12, 30, 14, 22));
        when(tx.getMedioPago()).thenReturn("WEBPAY");
        when(tx.getMontoClp()).thenReturn(new BigDecimal("124500"));
        when(tx.getEstado()).thenReturn("PAGADO");
        when(tx.getResultado()).thenReturn("Aprobado (Flow)");
        when(repository.obtenerConciliacionTransacciones(inicio, finExclusivo, "FLOW", "PAGADO"))
                .thenReturn(List.of(tx));

        var motivo = mock(ReporteFinancieroRepository.MotivoReembolsoProjection.class);
        when(motivo.getMotivo()).thenReturn("Cancelación de vuelo");
        when(motivo.getCantidad()).thenReturn(4L);
        when(repository.obtenerMotivosReembolso(inicio, finExclusivo, "FLOW"))
                .thenReturn(List.of(motivo));

        when(repository.listarPasarelasDisponibles()).thenReturn(List.of("FLOW"));

        ReporteFinancieroResponse resp = service.obtener(
                new FiltroReporteFinancieroRequest(desde, hasta, "flow", EstadoPago.PAGADO));

        assertThat(resp.pasarela()).isEqualTo("FLOW");
        assertThat(resp.pasarelasDisponibles()).containsExactly("FLOW");
        assertThat(resp.kpis().recaudacionConfirmadaClp()).isEqualByComparingTo("1200000");
        assertThat(resp.kpis().deltaRecaudacionPct()).isEqualByComparingTo("20.0");
        assertThat(resp.kpis().deltaPagosPct()).isEqualByComparingTo("10.0");
        assertThat(resp.kpis().deltaTasaExitoPct()).isEqualByComparingTo("5.0");
        assertThat(resp.kpis().reembolsosYCuponesClp()).isEqualByComparingTo("600000");
        assertThat(resp.kpis().deltaReembolsosPct()).isEqualByComparingTo("20.0");
        assertThat(resp.kpis().deltaExpiradasPct()).isEqualByComparingTo("-20.0");

        assertThat(resp.conciliacionTransacciones()).hasSize(1);
        assertThat(resp.conciliacionTransacciones().get(0).ordenFlow()).isEqualTo("#2948102");
        assertThat(resp.conciliacionTransacciones().get(0).fechaHora()).isEqualTo("30/12 14:22");
        assertThat(resp.gestionDevoluciones().porcentajeCanjeados()).isEqualByComparingTo("60.0");
        assertThat(resp.gestionDevoluciones().porcentajeVigentes()).isEqualByComparingTo("40.0");
        assertThat(resp.gestionDevoluciones().motivosReembolso()).hasSize(1);
    }

    @Test
    void obtener_cuandoPeriodoAnteriorSinDatos_retornaDeltasEnNullYListasVacias() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 30);
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();
        LocalDateTime inicioAnt = LocalDate.of(2026, 11, 1).atStartOfDay();

        var kpiActual = mock(ReporteFinancieroRepository.KpiPagosProjection.class);
        when(kpiActual.getRecaudacionConfirmadaClp()).thenReturn(new BigDecimal("100000"));
        when(kpiActual.getPagosProcesados()).thenReturn(2L);
        when(kpiActual.getTasaExitoPagoPct()).thenReturn(new BigDecimal("100.0"));
        when(repository.obtenerKpisPagos(inicio, finExclusivo, null, null)).thenReturn(kpiActual);

        var kpiAnt = mock(ReporteFinancieroRepository.KpiPagosProjection.class);
        when(kpiAnt.getRecaudacionConfirmadaClp()).thenReturn(BigDecimal.ZERO);
        when(kpiAnt.getPagosProcesados()).thenReturn(0L);
        when(kpiAnt.getTasaExitoPagoPct()).thenReturn(BigDecimal.ZERO);
        when(repository.obtenerKpisPagos(inicioAnt, inicio, null, null)).thenReturn(kpiAnt);

        var expEmpty = mock(ReporteFinancieroRepository.ReservasExpiradasProjection.class);
        when(expEmpty.getReservasExpiradas()).thenReturn(0L);
        when(expEmpty.getMontoExpiradoClp()).thenReturn(BigDecimal.ZERO);
        when(repository.obtenerReservasExpiradas(inicio, finExclusivo)).thenReturn(expEmpty);
        when(repository.obtenerReservasExpiradas(inicioAnt, inicio)).thenReturn(expEmpty);

        var cupEmpty = mock(ReporteFinancieroRepository.CuponesResumenProjection.class);
        when(cupEmpty.getCuponesEmitidosCantidad()).thenReturn(0L);
        when(cupEmpty.getCuponesEmitidosClp()).thenReturn(BigDecimal.ZERO);
        when(cupEmpty.getCuponesUtilizadosCantidad()).thenReturn(0L);
        when(cupEmpty.getCuponesUtilizadosClp()).thenReturn(BigDecimal.ZERO);
        when(repository.obtenerResumenCupones(inicio, finExclusivo, null)).thenReturn(cupEmpty);
        when(repository.obtenerResumenCupones(inicioAnt, inicio, null)).thenReturn(cupEmpty);

        when(repository.obtenerMontoReembolsosFlow(inicio, finExclusivo, null)).thenReturn(BigDecimal.ZERO);
        when(repository.obtenerMontoReembolsosFlow(inicioAnt, inicio, null)).thenReturn(BigDecimal.ZERO);
        when(repository.obtenerEvolucionDiaria(inicio, finExclusivo, null, null)).thenReturn(List.of());
        when(repository.obtenerParticipacionMediosPago(inicio, finExclusivo, null, null)).thenReturn(List.of());
        when(repository.obtenerConciliacionTransacciones(inicio, finExclusivo, null, null)).thenReturn(List.of());
        when(repository.obtenerMotivosReembolso(inicio, finExclusivo, null)).thenReturn(List.of());
        when(repository.listarPasarelasDisponibles()).thenReturn(List.of("FLOW"));

        ReporteFinancieroResponse resp = service.obtener(
                new FiltroReporteFinancieroRequest(desde, hasta, null, null));

        assertThat(resp.kpis().deltaRecaudacionPct()).isNull();
        assertThat(resp.kpis().deltaPagosPct()).isNull();
        assertThat(resp.kpis().deltaTasaExitoPct()).isNull();
        assertThat(resp.kpis().deltaReembolsosPct()).isNull();
        assertThat(resp.kpis().deltaExpiradasPct()).isNull();
        assertThat(resp.evolucionDiaria()).isEmpty();
        assertThat(resp.participacionMediosPago()).isEmpty();
        assertThat(resp.conciliacionTransacciones()).isEmpty();
        assertThat(resp.gestionDevoluciones().porcentajeCanjeados()).isEqualByComparingTo("0.0");
        assertThat(resp.gestionDevoluciones().porcentajeVigentes()).isEqualByComparingTo("0.0");
        assertThat(resp.gestionDevoluciones().motivosReembolso()).isEmpty();
    }

    @Test
    void obtener_cuandoRangoInvalido_lanzaReglaNegocioException() {
        var filtro = new FiltroReporteFinancieroRequest(
                LocalDate.of(2026, 12, 30),
                LocalDate.of(2026, 12, 1),
                null,
                null);

        assertThatThrownBy(() -> service.obtener(filtro))
                .isInstanceOf(ReglaNegocioException.class);

        verifyNoInteractions(repository);
    }
}
