package com.banduairlines.service.impl;

import com.banduairlines.dto.busqueda.ProgramacionVueloResponse;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.model.Aeropuerto;
import com.banduairlines.model.Avion;
import com.banduairlines.model.Ruta;
import com.banduairlines.model.SeguimientoVuelo;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.enums.EstadoVuelo;
import com.banduairlines.model.enums.OrigenEvento;
import com.banduairlines.repository.SeguimientoVueloRepository;
import com.banduairlines.repository.VueloAdminRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VueloAdminServiceImplTest {

    private static final LocalDateTime SALIDA = LocalDateTime.of(2026, 12, 20, 10, 0);

    @Mock
    private VueloAdminRepository vueloRepository;

    @Mock
    private SeguimientoVueloRepository seguimientoRepository;

    @InjectMocks
    private VueloAdminServiceImpl vueloService;

    @Test
    void listar_usaElEstadoDeTrackingSiExiste() {
        when(vueloRepository.findAllByOrderBySalidaProgramadaDesc())
                .thenReturn(List.of(vuelo(1L, "BA101"), vuelo(2L, "BA102")));
        when(seguimientoRepository.findByVueloIdInOrderBySalidaProgramadaAsc(List.of(1L, 2L)))
                .thenReturn(List.of(seguimientoCancelado(1L)));

        List<ProgramacionVueloResponse> resultado = vueloService.listar();

        assertThat(resultado).extracting(ProgramacionVueloResponse::codigoVuelo)
                .containsExactly("BA101", "BA102");
        assertThat(resultado).extracting(ProgramacionVueloResponse::estado)
                .containsExactly("CANCELADO", "PROGRAMADO");
    }

    @Test
    void obtenerPorId_retornaLosDatosDelVuelo() {
        when(vueloRepository.findById(1L)).thenReturn(Optional.of(vuelo(1L, "BA101")));
        when(seguimientoRepository.findByVueloIdInOrderBySalidaProgramadaAsc(List.of(1L)))
                .thenReturn(List.of());

        ProgramacionVueloResponse resultado = vueloService.obtenerPorId(1L);

        assertThat(resultado.id()).isEqualTo(1L);
        assertThat(resultado.rutaId()).isEqualTo(3L);
        assertThat(resultado.origenCodigoIata()).isEqualTo("SCL");
        assertThat(resultado.destinoCodigoIata()).isEqualTo("ZCO");
        assertThat(resultado.aeronaveId()).isEqualTo(6L);
        assertThat(resultado.aeronaveMatricula()).isEqualTo("CC-BNA");
        assertThat(resultado.duracionMinutos()).isEqualTo(90);
        assertThat(resultado.estado()).isEqualTo("PROGRAMADO");
    }

    @Test
    void obtenerPorId_vueloNoExiste() {
        when(vueloRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> vueloService.obtenerPorId(99L))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Vuelo no encontrado con ID: 99");

        verifyNoInteractions(seguimientoRepository);
    }

    private Vuelo vuelo(Long id, String codigo) {
        return Vuelo.builder()
                .id(id)
                .codigoVuelo(codigo)
                .ruta(Ruta.builder()
                        .id(3L)
                        .origen(Aeropuerto.builder().codigoIata("SCL").build())
                        .destino(Aeropuerto.builder().codigoIata("ZCO").build())
                        .build())
                .aeronave(Avion.builder().id(6L).matricula("CC-BNA").modelo("Airbus A320").build())
                .salidaProgramada(SALIDA)
                .llegadaProgramada(SALIDA.plusMinutes(90))
                .build();
    }

    private SeguimientoVuelo seguimientoCancelado(Long vueloId) {
        SeguimientoVuelo seguimiento = SeguimientoVuelo.iniciar(
                vueloId, "BA101", "SCL", "ZCO", SALIDA, SALIDA.plusMinutes(90), SALIDA.minusDays(2));
        seguimiento.transicionar(
                EstadoVuelo.CANCELADO, OrigenEvento.MANUAL, "Clima", 1L, null, SALIDA.minusDays(1));
        return seguimiento;
    }
}
