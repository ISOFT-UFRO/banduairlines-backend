package com.banduairlines.controller.reportes;

import com.banduairlines.dto.reportes.FiltroReporteComercialRequest;
import com.banduairlines.dto.reportes.FiltroReporteFidelizacionRequest;
import com.banduairlines.dto.reportes.FiltroReporteFinancieroRequest;
import com.banduairlines.dto.reportes.FiltroReporteOperacionalRequest;
import com.banduairlines.dto.reportes.ReporteComercialResponse;
import com.banduairlines.dto.reportes.ReporteFidelizacionResponse;
import com.banduairlines.dto.reportes.ReporteFinancieroResponse;
import com.banduairlines.dto.reportes.ReporteGeneralResponse;
import com.banduairlines.dto.reportes.ReporteOperacionalResponse;
import com.banduairlines.dto.reportes.ReporteResumen3DiasResponse;
import com.banduairlines.exception.GlobalExceptionHandler;
import com.banduairlines.model.enums.ClaseCabina;
import com.banduairlines.model.enums.EstadoPago;
import com.banduairlines.model.enums.Nivel;
import com.banduairlines.service.reportes.ReporteComercialService;
import com.banduairlines.service.reportes.ReporteFidelizacionService;
import com.banduairlines.service.reportes.ReporteFinancieroService;
import com.banduairlines.service.reportes.ReporteGeneralService;
import com.banduairlines.service.reportes.ReporteOperacionalService;
import com.banduairlines.service.reportes.ReporteResumen3DiasService;
import com.banduairlines.service.reportes.ReporteService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReporteControllerTest {

    @Mock
    private ReporteService reporteService;

    @Mock
    private ReporteGeneralService reporteGeneralService;

    @Mock
    private ReporteOperacionalService reporteOperacionalService;

    @Mock
    private ReporteComercialService reporteComercialService;

    @Mock
    private ReporteFinancieroService reporteFinancieroService;

    @Mock
    private ReporteFidelizacionService reporteFidelizacionService;

    @Mock
    private ReporteResumen3DiasService reporteResumen3DiasService;

    private MockMvc mockMvc;
    private LocalValidatorFactoryBean validador;

    @BeforeEach
    void preparar() {
        validador = new LocalValidatorFactoryBean();
        validador.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new ReporteController(
                        reporteService,
                        reporteGeneralService,
                        reporteOperacionalService,
                        reporteComercialService,
                        reporteFinancieroService,
                        reporteFidelizacionService,
                        reporteResumen3DiasService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validador)
                .build();
    }

    @AfterEach
    void cerrarValidador() {
        validador.close();
    }

    @Test
    void obtenerGeneral_conFechasValidas_retorna200() throws Exception {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 31);

        ReporteGeneralResponse respuesta = new ReporteGeneralResponse(
                new ReporteGeneralResponse.Kpis(
                        new BigDecimal("100000"),
                        2L,
                        new BigDecimal("15000"),
                        new BigDecimal("75.5"),
                        new BigDecimal("90.0")),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                Map.of("ACTIVA", 3L, "MANTENIMIENTO", 0L, "RETIRADA", 0L));

        when(reporteGeneralService.obtener(desde, hasta)).thenReturn(respuesta);

        mockMvc.perform(get("/api/v1/admin/reportes/general")
                        .param("desde", "2026-12-01")
                        .param("hasta", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis.ingresosTotales").value(100000))
                .andExpect(jsonPath("$.kpis.boletosVendidos").value(2))
                .andExpect(jsonPath("$.estadoFlota.ACTIVA").value(3));

        verify(reporteGeneralService).obtener(desde, hasta);
    }

    @Test
    void obtenerGeneral_sinFechas_retorna400() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reportes/general"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(reporteGeneralService);
    }

    @Test
    void obtenerOperacional_conFiltrosValidos_retorna200() throws Exception {
        LocalDate desde = LocalDate.of(2026, 5, 16);
        LocalDate hasta = LocalDate.of(2026, 6, 16);
        FiltroReporteOperacionalRequest filtro =
                new FiltroReporteOperacionalRequest(desde, hasta, 3L, ClaseCabina.ECONOMY);

        ReporteOperacionalResponse respuesta = new ReporteOperacionalResponse(
                desde,
                hasta,
                LocalDate.of(2026, 10, 17),
                3L,
                "ECONOMY",
                new ReporteOperacionalResponse.Kpis(
                        new BigDecimal("89.2"),
                        new BigDecimal("1.5"),
                        new BigDecimal("84.6"),
                        new BigDecimal("2.4"),
                        494L,
                        new BigDecimal("4.1"),
                        14820L,
                        new BigDecimal("8.7"),
                        new ReporteOperacionalResponse.EstadoFlota(14L, 2L, 0L, 16L)),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                new ReporteOperacionalResponse.ResumenEventosEstado(34L, 460L, 494L));

        when(reporteOperacionalService.obtener(filtro)).thenReturn(respuesta);

        mockMvc.perform(get("/api/v1/admin/reportes/operacional")
                        .param("desde", "2026-05-16")
                        .param("hasta", "2026-06-16")
                        .param("rutaId", "3")
                        .param("claseCabina", "ECONOMY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaMinimaDisponible").value("2026-10-17"))
                .andExpect(jsonPath("$.kpis.puntualidadOtpPct").value(89.2))
                .andExpect(jsonPath("$.kpis.flota.total").value(16))
                .andExpect(jsonPath("$.eventosCambioEstado.cambiosManuales").value(34));

        verify(reporteOperacionalService).obtener(filtro);
    }

    @Test
    void obtenerOperacional_conRangoMultiAnio_retorna200() throws Exception {
        LocalDate desde = LocalDate.of(2024, 1, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 31);
        FiltroReporteOperacionalRequest filtro =
                new FiltroReporteOperacionalRequest(desde, hasta, null, null);

        ReporteOperacionalResponse respuesta = new ReporteOperacionalResponse(
                desde,
                hasta,
                null,
                null,
                null,
                new ReporteOperacionalResponse.Kpis(
                        new BigDecimal("85.0"),
                        null,
                        new BigDecimal("70.0"),
                        null,
                        100L,
                        null,
                        2000L,
                        null,
                        new ReporteOperacionalResponse.EstadoFlota(3L, 1L, 1L, 5L)),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                new ReporteOperacionalResponse.ResumenEventosEstado(0L, 0L, 0L));

        when(reporteOperacionalService.obtener(filtro)).thenReturn(respuesta);

        mockMvc.perform(get("/api/v1/admin/reportes/operacional")
                        .param("desde", "2024-01-01")
                        .param("hasta", "2026-12-31"))
                .andExpect(status().isOk());

        verify(reporteOperacionalService).obtener(filtro);
    }

    @Test
    void obtenerOperacional_sinFechas_retorna400() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reportes/operacional"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(reporteOperacionalService);
    }

    @Test
    void obtenerComercial_conFiltrosValidos_retorna200() throws Exception {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 30);
        FiltroReporteComercialRequest filtro =
                new FiltroReporteComercialRequest(desde, hasta, 2L, 1L);

        ReporteComercialResponse respuesta = new ReporteComercialResponse(
                desde,
                hasta,
                LocalDate.of(2026, 10, 15),
                2L,
                1L,
                new ReporteComercialResponse.Kpis(
                        new BigDecimal("1248540000"),
                        new BigDecimal("14.2"),
                        14820L,
                        new BigDecimal("8.7"),
                        new BigDecimal("84246"),
                        new BigDecimal("5.1"),
                        new BigDecimal("184210000"),
                        new BigDecimal("12.5"),
                        new BigDecimal("14.7"),
                        new BigDecimal("84.6"),
                        new BigDecimal("2.4")),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                new ReporteComercialResponse.ResumenComprasExtras(
                        new BigDecimal("64.2"),
                        new BigDecimal("12420")));

        when(reporteComercialService.obtener(filtro)).thenReturn(respuesta);

        mockMvc.perform(get("/api/v1/admin/reportes/comercial")
                        .param("desde", "2026-12-01")
                        .param("hasta", "2026-12-30")
                        .param("rutaId", "2")
                        .param("packTarifarioId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaMinimaDisponible").value("2026-10-15"))
                .andExpect(jsonPath("$.kpis.ingresosTotalesClp").value(1248540000))
                .andExpect(jsonPath("$.kpis.boletosVendidos").value(14820))
                .andExpect(jsonPath("$.resumenComprasExtras.porcentajePasajerosConExtras").value(64.2));

        verify(reporteComercialService).obtener(filtro);
    }

    @Test
    void obtenerComercial_sinFechas_retorna400() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reportes/comercial"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(reporteComercialService);
    }

    @Test
    void obtenerFinanciero_conFiltrosValidos_retorna200() throws Exception {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 30);
        FiltroReporteFinancieroRequest filtro =
                new FiltroReporteFinancieroRequest(desde, hasta, "FLOW", EstadoPago.PAGADO);

        ReporteFinancieroResponse respuesta = new ReporteFinancieroResponse(
                desde,
                hasta,
                LocalDate.of(2026, 10, 15),
                "FLOW",
                "PAGADO",
                List.of("FLOW"),
                new ReporteFinancieroResponse.Kpis(
                        new BigDecimal("1248540000"),
                        new BigDecimal("14.2"),
                        8940L,
                        new BigDecimal("9.1"),
                        new BigDecimal("94.6"),
                        new BigDecimal("1.2"),
                        new BigDecimal("24810000"),
                        new BigDecimal("-4.5"),
                        184L,
                        412L,
                        new BigDecimal("-6.0"),
                        new BigDecimal("34600000")),
                List.of(),
                List.of(),
                List.of(),
                new ReporteFinancieroResponse.GestionDevoluciones(
                        184L,
                        new BigDecimal("24810000"),
                        112L,
                        new BigDecimal("14220000"),
                        new BigDecimal("61.0"),
                        new BigDecimal("39.0"),
                        List.of()));

        when(reporteFinancieroService.obtener(filtro)).thenReturn(respuesta);

        mockMvc.perform(get("/api/v1/admin/reportes/financiero")
                        .param("desde", "2026-12-01")
                        .param("hasta", "2026-12-30")
                        .param("pasarela", "FLOW")
                        .param("estadoPago", "PAGADO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaMinimaDisponible").value("2026-10-15"))
                .andExpect(jsonPath("$.pasarelasDisponibles[0]").value("FLOW"))
                .andExpect(jsonPath("$.kpis.recaudacionConfirmadaClp").value(1248540000))
                .andExpect(jsonPath("$.kpis.tasaExitoPagoPct").value(94.6))
                .andExpect(jsonPath("$.gestionDevoluciones.porcentajeCanjeados").value(61.0));

        verify(reporteFinancieroService).obtener(filtro);
    }

    @Test
    void obtenerFinanciero_sinFechas_retorna400() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reportes/financiero"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(reporteFinancieroService);
    }

    @Test
    void obtenerFidelizacion_conFiltrosValidos_retorna200() throws Exception {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 30);
        FiltroReporteFidelizacionRequest filtro =
                new FiltroReporteFidelizacionRequest(desde, hasta, Nivel.ORO, 1L);

        ReporteFidelizacionResponse respuesta = new ReporteFidelizacionResponse(
                desde,
                hasta,
                LocalDate.of(2026, 10, 1),
                "ORO",
                1L,
                new ReporteFidelizacionResponse.Kpis(
                        1240L,
                        new BigDecimal("18.4"),
                        24850L,
                        new BigDecimal("5.2"),
                        4820000L,
                        new BigDecimal("12.6"),
                        1640000L,
                        new BigDecimal("6.4"),
                        1150L,
                        new BigDecimal("8.0"),
                        new BigDecimal("32400000")),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                new ReporteFidelizacionResponse.BeneficiosPrograma(
                        3420L,
                        new BigDecimal("14.2")));

        when(reporteFidelizacionService.obtener(filtro)).thenReturn(respuesta);

        mockMvc.perform(get("/api/v1/admin/reportes/fidelizacion")
                        .param("desde", "2026-12-01")
                        .param("hasta", "2026-12-30")
                        .param("nivelSocio", "ORO")
                        .param("promocionId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaMinimaDisponible").value("2026-10-01"))
                .andExpect(jsonPath("$.kpis.nuevosSocios").value(1240))
                .andExpect(jsonPath("$.kpis.millasAcumuladas").value(4820000))
                .andExpect(jsonPath("$.beneficiosPrograma.porcentajeBoletosConSocio").value(14.2));

        verify(reporteFidelizacionService).obtener(filtro);
    }

    @Test
    void obtenerFidelizacion_sinFechas_retorna400() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reportes/fidelizacion"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(reporteFidelizacionService);
    }

    @Test
    void obtenerResumen3Dias_conFechasValidas_retorna200() throws Exception {
        LocalDate desde = LocalDate.of(2026, 12, 29);
        LocalDate hasta = LocalDate.of(2026, 12, 31);

        ReporteResumen3DiasResponse respuesta = new ReporteResumen3DiasResponse(
                desde,
                hasta,
                LocalDate.of(2026, 10, 15),
                new ReporteResumen3DiasResponse.Kpis(
                        new BigDecimal("128450000"),
                        new BigDecimal("8.2"),
                        new BigDecimal("86.2"),
                        new BigDecimal("1.4"),
                        new BigDecimal("91.0"),
                        new BigDecimal("2.1"),
                        1520L,
                        new BigDecimal("4.5"),
                        48L,
                        new BigDecimal("0.0")),
                List.of(new ReporteResumen3DiasResponse.DiaResumen(
                        desde,
                        new BigDecimal("45890000"),
                        new BigDecimal("39040000"),
                        new BigDecimal("6850000"),
                        542L,
                        new BigDecimal("88.1"),
                        16L,
                        14L,
                        2L,
                        0L,
                        0L,
                        new BigDecimal("87.5"),
                        new BigDecimal("13.0"),
                        298L,
                        null)));

        when(reporteResumen3DiasService.obtener(desde, hasta)).thenReturn(respuesta);

        mockMvc.perform(get("/api/v1/admin/reportes/resumen-3dias")
                        .param("desde", "2026-12-29")
                        .param("hasta", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaMinimaDisponible").value("2026-10-15"))
                .andExpect(jsonPath("$.kpis.ingresosTotalesClp").value(128450000))
                .andExpect(jsonPath("$.kpis.vuelosOperados").value(48))
                .andExpect(jsonPath("$.dias[0].vuelosEnHora").value(14));

        verify(reporteResumen3DiasService).obtener(desde, hasta);
    }

    @Test
    void obtenerResumen3Dias_sinFechas_retorna400() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reportes/resumen-3dias"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(reporteResumen3DiasService);
    }
}
