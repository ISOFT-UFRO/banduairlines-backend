package com.banduairlines.controller.admin;

import com.banduairlines.dto.admin.AeropuertoAdminRequest;
import com.banduairlines.dto.admin.AeropuertoAdminResponse;
import com.banduairlines.exception.GlobalExceptionHandler;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.service.admin.AeropuertoAdminService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AeropuertoAdminControllerTest {

    private static final String RUTA = "/api/v1/admin/aeropuertos";

    private static final String JSON_VALIDO = """
            {"codigoIata": "SCL", "nombre": "Arturo Merino Benítez", "ciudad": "Santiago", "pais": "Chile"}
            """;

    @Mock
    private AeropuertoAdminService aeropuertoService;

    @InjectMocks
    private AeropuertoAdminController aeropuertoController;

    private MockMvc mockMvc;

    private final AeropuertoAdminRequest solicitud = new AeropuertoAdminRequest(
            "SCL", "Arturo Merino Benítez", "Santiago", "Chile", null);

    private final AeropuertoAdminResponse respuesta = new AeropuertoAdminResponse(
            1L, "SCL", "Arturo Merino Benítez", "Santiago", "Chile", "America/Santiago");

    @BeforeEach
    void preparar() {
        mockMvc = MockMvcBuilders.standaloneSetup(aeropuertoController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listarAeropuertos_retorna200() throws Exception {
        when(aeropuertoService.listar()).thenReturn(List.of(respuesta));

        mockMvc.perform(get(RUTA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].codigoIata").value("SCL"));
    }

    @Test
    void obtenerAeropuerto_inexistenteRetorna404() throws Exception {
        when(aeropuertoService.obtenerPorId(99L))
                .thenThrow(new RecursoNoEncontradoException("Aeropuerto no encontrado con ID: 99"));

        mockMvc.perform(get(RUTA + "/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RECURSO_NO_ENCONTRADO"));
    }

    @Test
    void crearAeropuerto_retorna201() throws Exception {
        when(aeropuertoService.crear(solicitud)).thenReturn(respuesta);

        mockMvc.perform(post(RUTA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.zonaHoraria").value("America/Santiago"));
    }

    @Test
    void actualizarAeropuerto_retorna200() throws Exception {
        when(aeropuertoService.actualizar(1L, solicitud)).thenReturn(respuesta);

        mockMvc.perform(put(RUTA + "/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"scl", "SC", "SCLL", "S1L", ""})
    void actualizarAeropuerto_codigoInvalidoRetorna400(String codigo) throws Exception {
        mockMvc.perform(put(RUTA + "/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_VALIDO.replace("SCL", codigo)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION"));

        verifyNoInteractions(aeropuertoService);
    }

    @Test
    void eliminarAeropuerto_retorna204() throws Exception {
        mockMvc.perform(delete(RUTA + "/1"))
                .andExpect(status().isNoContent());

        verify(aeropuertoService).eliminar(1L);
    }
}
