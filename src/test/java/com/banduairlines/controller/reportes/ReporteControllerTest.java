package com.banduairlines.controller.reportes;

import com.banduairlines.dto.reportes.ReporteGeneralResponse;
import com.banduairlines.exception.GlobalExceptionHandler;
import com.banduairlines.service.reportes.ReporteGeneralService;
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

    private MockMvc mockMvc;
    private LocalValidatorFactoryBean validador;

    @BeforeEach
    void preparar() {
        validador = new LocalValidatorFactoryBean();
        validador.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new ReporteController(reporteService, reporteGeneralService))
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
}
