package com.banduairlines.service.impl;

import com.banduairlines.dto.admin.AeropuertoAdminRequest;
import com.banduairlines.dto.admin.AeropuertoAdminResponse;
import com.banduairlines.exception.ConflictoException;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.Aeropuerto;
import com.banduairlines.repository.AeropuertoAdminRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AeropuertoAdminServiceImplTest {

    private static final String ZONA_BUENOS_AIRES = "America/Argentina/Buenos_Aires";

    @Mock
    private AeropuertoAdminRepository aeropuertoRepository;

    @InjectMocks
    private AeropuertoAdminServiceImpl aeropuertoService;

    private Aeropuerto aeropuerto;

    @BeforeEach
    void preparar() {
        aeropuerto = Aeropuerto.builder()
                .id(4L)
                .codigoIata("ABA")
                .nombre("Ezeiza")
                .ciudad("Buenos aires")
                .pais("Argentina")
                .zonaHoraria("America/Santiago")
                .build();
    }

    @Test
    void listar_retornaLosAeropuertos() {
        when(aeropuertoRepository.findAllByOrderByCiudadAscCodigoIataAsc())
                .thenReturn(List.of(aeropuerto));

        assertThat(aeropuertoService.listar()).containsExactly(new AeropuertoAdminResponse(
                4L, "ABA", "Ezeiza", "Buenos aires", "Argentina", "America/Santiago"));
    }

    @Test
    void obtenerPorId_noExiste() {
        when(aeropuertoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> aeropuertoService.obtenerPorId(99L))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Aeropuerto no encontrado con ID: 99");
    }

    @Test
    void crear_sinZonaHorariaUsaSantiago() {
        when(aeropuertoRepository.save(any(Aeropuerto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        AeropuertoAdminResponse resultado = aeropuertoService.crear(solicitud("PMC", null));

        assertThat(resultado.codigoIata()).isEqualTo("PMC");
        assertThat(resultado.zonaHoraria()).isEqualTo("America/Santiago");
    }

    @Test
    void crear_rechazaCodigoRepetido() {
        when(aeropuertoRepository.existsByCodigoIata("SCL")).thenReturn(true);

        assertThatThrownBy(() -> aeropuertoService.crear(solicitud("SCL", null)))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya existe un aeropuerto con el código IATA: SCL");

        verify(aeropuertoRepository, never()).save(any());
    }

    @Test
    void crear_rechazaZonaHorariaInexistente() {
        assertThatThrownBy(() -> aeropuertoService.crear(solicitud("PMC", "Chile/Stgo")))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessage("La zona horaria no existe: Chile/Stgo");

        verify(aeropuertoRepository, never()).save(any());
    }

    @Test
    void actualizar_mismoCodigoPermiteCambiarLosDemasDatos() {
        when(aeropuertoRepository.findById(4L)).thenReturn(Optional.of(aeropuerto));
        when(aeropuertoRepository.save(aeropuerto)).thenReturn(aeropuerto);

        AeropuertoAdminResponse resultado = aeropuertoService.actualizar(
                4L, solicitud("ABA", ZONA_BUENOS_AIRES));

        assertThat(resultado).isEqualTo(new AeropuertoAdminResponse(
                4L, "ABA", "Nombre nuevo", "Ciudad nueva", "País nuevo", ZONA_BUENOS_AIRES));
        verify(aeropuertoRepository, never()).contarRutas(4L);
    }

    @Test
    void actualizar_sinZonaHorariaConservaLaActual() {
        aeropuerto.setZonaHoraria(ZONA_BUENOS_AIRES);
        when(aeropuertoRepository.findById(4L)).thenReturn(Optional.of(aeropuerto));
        when(aeropuertoRepository.save(aeropuerto)).thenReturn(aeropuerto);

        assertThat(aeropuertoService.actualizar(4L, solicitud("ABA", " ")).zonaHoraria())
                .isEqualTo(ZONA_BUENOS_AIRES);
    }

    @Test
    void actualizar_rechazaCambiarCodigoConRutas() {
        when(aeropuertoRepository.findById(4L)).thenReturn(Optional.of(aeropuerto));
        when(aeropuertoRepository.contarRutas(4L)).thenReturn(1L);

        assertThatThrownBy(() -> aeropuertoService.actualizar(4L, solicitud("EZE", null)))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("tiene rutas asociadas");

        assertThat(aeropuerto.getCodigoIata()).isEqualTo("ABA");
        verify(aeropuertoRepository, never()).save(any());
    }

    @Test
    void actualizar_rechazaCodigoDeOtroAeropuerto() {
        when(aeropuertoRepository.findById(4L)).thenReturn(Optional.of(aeropuerto));
        when(aeropuertoRepository.existsByCodigoIata("SCL")).thenReturn(true);

        assertThatThrownBy(() -> aeropuertoService.actualizar(4L, solicitud("SCL", null)))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya existe un aeropuerto con el código IATA: SCL");

        verify(aeropuertoRepository, never()).save(any());
    }

    @Test
    void eliminar_sinRutas() {
        when(aeropuertoRepository.findById(4L)).thenReturn(Optional.of(aeropuerto));
        when(aeropuertoRepository.contarRutas(4L)).thenReturn(0L);

        aeropuertoService.eliminar(4L);

        verify(aeropuertoRepository).delete(aeropuerto);
    }

    @Test
    void eliminar_rechazaAeropuertoConRutas() {
        when(aeropuertoRepository.findById(4L)).thenReturn(Optional.of(aeropuerto));
        when(aeropuertoRepository.contarRutas(4L)).thenReturn(2L);

        assertThatThrownBy(() -> aeropuertoService.eliminar(4L))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("tiene rutas asociadas");

        verify(aeropuertoRepository, never()).delete(any());
    }

    private AeropuertoAdminRequest solicitud(String codigoIata, String zonaHoraria) {
        return new AeropuertoAdminRequest(
                codigoIata, "Nombre nuevo", "Ciudad nueva", "País nuevo", zonaHoraria);
    }
}
