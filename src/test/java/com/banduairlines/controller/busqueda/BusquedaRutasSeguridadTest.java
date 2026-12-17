package com.banduairlines.controller.busqueda;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.banduairlines.dto.busqueda.DetalleCotizacionResponse;
import com.banduairlines.dto.busqueda.ProgramacionVueloResponse;
import com.banduairlines.dto.busqueda.ResumenPasajerosResponse;
import com.banduairlines.repository.UsuarioRepository;
import com.banduairlines.security.JwtAuthenticationFilter;
import com.banduairlines.security.MethodSecurityConfig;
import com.banduairlines.security.RestAccessDeniedHandler;
import com.banduairlines.security.RestAuthenticationEntryPoint;
import com.banduairlines.security.SecurityConfig;
import com.banduairlines.service.busqueda.BusquedaVueloService;
import com.banduairlines.service.busqueda.CotizacionService;
import com.banduairlines.service.busqueda.ItinerarioBusquedaService;
import com.banduairlines.service.busqueda.PasajerosBusquedaService;
import com.banduairlines.service.impl.JwtService;

@WebMvcTest(controllers = {BusquedaVueloController.class, CotizacionController.class},
        properties = "app.security.enabled=true")
@Import({SecurityConfig.class, MethodSecurityConfig.class, JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
class BusquedaRutasSeguridadTest {

    private static final String VUELO = """
            {"codigoVuelo":"TST100","rutaId":1,"aeronaveId":1,
             "salidaProgramada":"2099-01-10T08:00:00","llegadaProgramada":"2099-01-10T10:00:00"}
            """;
    private static final String COTIZACION = """
            {"vueloId":7,"tarifaId":11,"claseCabina":"ECONOMY",
             "cantidadAdultos":1,"cantidadNinos":0,"cantidadBebes":0}
            """;

    @Autowired
    private MockMvc mockMvc;

    // Dependencias del filtro JWT de Cuentas; los tests autentican con spring-security-test.
    @MockitoBean private JwtService jwtService;
    @MockitoBean private UsuarioRepository usuarioRepository;

    @MockitoBean private BusquedaVueloService busquedaVueloService;
    @MockitoBean private ItinerarioBusquedaService itinerarioBusquedaService;
    @MockitoBean private PasajerosBusquedaService pasajerosBusquedaService;
    @MockitoBean private CotizacionService cotizacionService;

    @Test
    void programarVuelo_sinSesion_devuelve401() throws Exception {
        mockMvc.perform(post("/api/v1/busqueda/vuelos").contentType(MediaType.APPLICATION_JSON).content(VUELO))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(busquedaVueloService);
    }

    @Test
    void programarVuelo_comoPasajero_devuelve403() throws Exception {
        mockMvc.perform(post("/api/v1/busqueda/vuelos").with(user("pasajero").roles("PASAJERO"))
                        .contentType(MediaType.APPLICATION_JSON).content(VUELO))
                .andExpect(status().isForbidden());
        verifyNoInteractions(busquedaVueloService);
    }

    @Test
    void modificarVuelo_comoPasajero_devuelve403() throws Exception {
        mockMvc.perform(put("/api/v1/busqueda/vuelos/5").with(user("pasajero").roles("PASAJERO"))
                        .contentType(MediaType.APPLICATION_JSON).content(VUELO))
                .andExpect(status().isForbidden());
        verifyNoInteractions(busquedaVueloService);
    }

    @Test
    void programarYModificarVuelo_comoAdministrador_funciona() throws Exception {
        ProgramacionVueloResponse respuesta = ProgramacionVueloResponse.builder().id(5L).build();
        when(busquedaVueloService.programarVuelo(any())).thenReturn(respuesta);
        when(busquedaVueloService.modificarProgramacionVuelo(eq(5L), any())).thenReturn(respuesta);

        mockMvc.perform(post("/api/v1/busqueda/vuelos").with(user("admin").roles("ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(VUELO))
                .andExpect(status().isCreated());
        mockMvc.perform(put("/api/v1/busqueda/vuelos/5").with(user("admin").roles("ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(VUELO))
                .andExpect(status().isOk());
    }

    @Test
    void disponibilidad_sinSesion_sigueSiendoPublica() throws Exception {
        when(pasajerosBusquedaService.validarYResumir(any())).thenReturn(new ResumenPasajerosResponse(1, 0, 0, 1, 1));
        when(busquedaVueloService.obtenerClasesCabinaDisponibles(anyLong(), anyLong())).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/busqueda/vuelos/7/disponibilidad"))
                .andExpect(status().isOk());
    }

    @Test
    void cotizar_sinSesion_esPublico() throws Exception {
        when(cotizacionService.calcularCotizacion(any())).thenReturn(new DetalleCotizacionResponse());

        mockMvc.perform(post("/api/v1/busqueda/cotizar").contentType(MediaType.APPLICATION_JSON).content(COTIZACION))
                .andExpect(status().isOk());
    }
}
