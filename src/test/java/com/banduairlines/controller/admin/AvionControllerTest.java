package com.banduairlines.controller.admin;

import com.banduairlines.dto.admin.ActualizarAvionRequest;
import com.banduairlines.dto.admin.AvionRequest;
import com.banduairlines.dto.admin.AvionResponse;
import com.banduairlines.exception.GlobalExceptionHandler;
import com.banduairlines.model.enums.Estado;
import com.banduairlines.service.admin.AvionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AvionControllerTest {

    @Mock
    private AvionService servicio;

    private MockMvc mockMvc;
    private LocalValidatorFactoryBean validador;

    @BeforeEach
    void preparar() {
        validador = new LocalValidatorFactoryBean();
        validador.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new AvionController(servicio))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validador)
                .build();
    }

    @AfterEach
    void cerrarValidador() {
        validador.close();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rechazarFilaInvalidaSinLlamarAlServicio(int fila)
            throws Exception {

        mockMvc.perform(post("/api/v1/admin/aeronaves")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoConFila(fila)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION"));

        verifyNoInteractions(servicio);
    }

    @Test
    void rechazarAsientoNuloSinLlamarAlServicio() throws Exception {
        String cuerpo = """
                {
                    "matricula": "CC-BNA",
                    "modelo": "Airbus A320",
                    "asientos": [null]
                }
                """;

        mockMvc.perform(post("/api/v1/admin/aeronaves")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION"));

        verifyNoInteractions(servicio);
    }

    @Test
    void aceptarSolicitudValidaYDevolverCreado() throws Exception {
        AvionResponse respuesta = AvionResponse.builder()
                .id(1L)
                .matricula("CC-BNA")
                .modelo("Airbus A320")
                .estado(Estado.ACTIVA)
                .totalAsientos(1)
                .build();

        when(servicio.crearAvion(any(AvionRequest.class)))
                .thenReturn(respuesta);

        mockMvc.perform(post("/api/v1/admin/aeronaves")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoConFila(1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.totalAsientos").value(1));

        verify(servicio).crearAvion(any(AvionRequest.class));
    }

    @Test
    void listarDevuelveLasAeronaves() throws Exception {
        AvionResponse respuesta = AvionResponse.builder()
                .id(1L)
                .matricula("CC-BNA")
                .modelo("Airbus A320")
                .estado(Estado.ACTIVA)
                .totalAsientos(60)
                .build();

        when(servicio.listar()).thenReturn(List.of(respuesta));

        mockMvc.perform(get("/api/v1/admin/aeronaves"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].matricula").value("CC-BNA"))
                .andExpect(jsonPath("$[0].estado").value("ACTIVA"))
                .andExpect(jsonPath("$[0].totalAsientos").value(60));
    }

    @Test
    void actualizarDevuelveLaAeronaveModificada() throws Exception {
        AvionResponse respuesta = AvionResponse.builder()
                .id(1L)
                .matricula("CC-BNA")
                .modelo("Airbus A320neo")
                .estado(Estado.ACTIVA)
                .totalAsientos(60)
                .build();

        when(servicio.actualizar(1L, new ActualizarAvionRequest("CC-BNA", "Airbus A320neo")))
                .thenReturn(respuesta);

        mockMvc.perform(put("/api/v1/admin/aeronaves/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"matricula": "CC-BNA", "modelo": "Airbus A320neo"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.modelo").value("Airbus A320neo"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"matricula\": \" \", \"modelo\": \"Airbus A320\"}",
            "{\"matricula\": \"CC-BNA\"}",
            "{\"matricula\": \"CC-1234567890123\", \"modelo\": \"Airbus A320\"}"
    })
    void actualizarRechazaDatosInvalidosSinLlamarAlServicio(String cuerpo) throws Exception {
        mockMvc.perform(put("/api/v1/admin/aeronaves/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION"));

        verifyNoInteractions(servicio);
    }

    @Test
    void cambiarEstadoDevuelveLaAeronaveActualizada() throws Exception {
        AvionResponse respuesta = AvionResponse.builder()
                .id(1L)
                .matricula("CC-BNA")
                .modelo("Airbus A320")
                .estado(Estado.MANTENIMIENTO)
                .totalAsientos(60)
                .build();

        when(servicio.cambiarEstado(1L, false)).thenReturn(respuesta);

        mockMvc.perform(patch("/api/v1/admin/aeronaves/1/estado")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.estado").value("MANTENIMIENTO"));
    }

    @Test
    void cambiarEstadoRechazaCuerpoSinActivoSinLlamarAlServicio() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/aeronaves/1/estado")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION"));

        verifyNoInteractions(servicio);
    }

    @Test
    void eliminarDevuelveSinContenido() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/aeronaves/1"))
                .andExpect(status().isNoContent());

        verify(servicio).eliminar(1L);
    }

    private String cuerpoConFila(int fila) {
        return """
                {
                    "matricula": "CC-BNA",
                    "modelo": "Airbus A320",
                    "asientos": [
                        {
                            "fila": %d,
                            "letra": "A",
                            "claseCabina": "ECONOMY",
                            "esPreferente": false
                        }
                    ]
                }
                """.formatted(fila);
    }
}