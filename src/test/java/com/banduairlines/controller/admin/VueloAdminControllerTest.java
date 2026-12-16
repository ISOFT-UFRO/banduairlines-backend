package com.banduairlines.controller.admin;

import com.banduairlines.dto.busqueda.ProgramacionVueloResponse;
import com.banduairlines.exception.GlobalExceptionHandler;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.service.admin.VueloAdminService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class VueloAdminControllerTest {

    @Mock
    private VueloAdminService vueloService;

    @InjectMocks
    private VueloAdminController vueloController;

    private MockMvc mockMvc;

    private final ProgramacionVueloResponse respuesta = ProgramacionVueloResponse.builder()
            .id(1L)
            .codigoVuelo("BA101")
            .aeronaveMatricula("CC-BNA")
            .estado("PROGRAMADO")
            .build();

    @BeforeEach
    void preparar() {
        mockMvc = MockMvcBuilders.standaloneSetup(vueloController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listarVuelos_retorna200() throws Exception {
        when(vueloService.listar()).thenReturn(List.of(respuesta));

        mockMvc.perform(get("/api/v1/admin/vuelos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].codigoVuelo").value("BA101"))
                .andExpect(jsonPath("$[0].estado").value("PROGRAMADO"));
    }

    @Test
    void obtenerVuelo_retorna200() throws Exception {
        when(vueloService.obtenerPorId(1L)).thenReturn(respuesta);

        mockMvc.perform(get("/api/v1/admin/vuelos/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.aeronaveMatricula").value("CC-BNA"));
    }

    @Test
    void obtenerVuelo_inexistenteRetorna404() throws Exception {
        when(vueloService.obtenerPorId(99L))
                .thenThrow(new RecursoNoEncontradoException("Vuelo no encontrado con ID: 99"));

        mockMvc.perform(get("/api/v1/admin/vuelos/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RECURSO_NO_ENCONTRADO"));
    }
}
