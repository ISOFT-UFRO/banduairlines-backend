package com.banduairlines.service.busqueda;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banduairlines.dto.busqueda.CapacidadCabinaItemDTO;
import com.banduairlines.dto.busqueda.ConfigurarCabinasRequest;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.Asiento;
import com.banduairlines.model.Avion;
import com.banduairlines.model.CapacidadCabinaVuelo;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.enums.ClaseCabina;
import com.banduairlines.repository.AsientoRepository;
import com.banduairlines.repository.CapacidadCabinaVueloRepository;
import com.banduairlines.repository.DisponibilidadBusquedaRepository;
import com.banduairlines.repository.VueloRepository;
import com.banduairlines.service.impl.ConfiguracionCabinaServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConfiguracionCabinaServiceImplTest {

    @Mock private VueloRepository vueloRepository;
    @Mock private CapacidadCabinaVueloRepository capacidadRepository;
    @Mock private AsientoRepository asientoRepository;
    @Mock private DisponibilidadBusquedaRepository disponibilidadRepository;

    private ConfiguracionCabinaServiceImpl servicio;

    @BeforeEach
    void preparar() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-17T12:00:00Z"), ZoneOffset.UTC);
        servicio = new ConfiguracionCabinaServiceImpl(
                vueloRepository, capacidadRepository, asientoRepository, disponibilidadRepository, clock);
        Vuelo vuelo = Vuelo.builder().id(7L).aeronave(Avion.builder().id(3L).build()).build();
        lenient().when(vueloRepository.findById(7L)).thenReturn(Optional.of(vuelo));
        lenient().when(asientoRepository.findByAeronaveId(3L))
                .thenReturn(Collections.nCopies(180, new Asiento()));
        lenient().when(capacidadRepository.saveAll(anyList()))
                .thenAnswer(invocacion -> invocacion.getArgument(0));
    }

    @Test
    void guardaLaCapacidadPorClaseReemplazandoLaAnterior() {
        var respuesta = servicio.configurarCabinas(7L, solicitud(
                item("business", 20), item("ECONOMY", 150), item("PREMIUM_ECONOMY", 0)));

        verify(capacidadRepository).eliminarPorVuelo(7L);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CapacidadCabinaVuelo>> guardadas = ArgumentCaptor.forClass(List.class);
        verify(capacidadRepository).saveAll(guardadas.capture());
        assertThat(guardadas.getValue())
                .extracting(CapacidadCabinaVuelo::getClaseCabina, CapacidadCabinaVuelo::getCapacidad)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(ClaseCabina.BUSINESS, 20),
                        org.assertj.core.groups.Tuple.tuple(ClaseCabina.ECONOMY, 150),
                        org.assertj.core.groups.Tuple.tuple(ClaseCabina.PREMIUM_ECONOMY, 0));
        assertThat(respuesta.getVueloId()).isEqualTo(7L);
        assertThat(respuesta.getCabinas()).extracting(CapacidadCabinaItemDTO::getClaseCabina)
                .containsExactly("ECONOMY", "PREMIUM_ECONOMY", "BUSINESS");
    }

    @Test
    void rechazaClasesRepetidas() {
        assertThatThrownBy(() -> servicio.configurarCabinas(7L, solicitud(item("ECONOMY", 10), item("economy", 5))))
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo("CLASE_CABINA_DUPLICADA");
        verify(capacidadRepository, never()).saveAll(anyList());
    }

    @Test
    void rechazaClaseDesconocida() {
        assertThatThrownBy(() -> servicio.configurarCabinas(7L, solicitud(item("PRIMERA", 10))))
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo("CLASE_CABINA_INVALIDA");
    }

    @Test
    void rechazaConfiguracionSinCabinasHabilitadas() {
        assertThatThrownBy(() -> servicio.configurarCabinas(7L, solicitud(item("ECONOMY", 0))))
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo("SIN_CABINAS_HABILITADAS");
    }

    @Test
    void rechazaCapacidadMayorALaAeronave() {
        assertThatThrownBy(() -> servicio.configurarCabinas(7L, solicitud(item("ECONOMY", 170), item("BUSINESS", 20))))
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo("CAPACIDAD_SUPERA_AERONAVE");
    }

    @Test
    void rechazaCapacidadMenorALasPlazasOcupadas() {
        when(disponibilidadRepository.contarPlazasOcupadas(eq(7L), any(), any())).thenReturn(0L);
        when(disponibilidadRepository.contarPlazasOcupadas(eq(7L), eq(ClaseCabina.BUSINESS), any())).thenReturn(12L);

        assertThatThrownBy(() -> servicio.configurarCabinas(7L, solicitud(item("ECONOMY", 100), item("BUSINESS", 10))))
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo("CAPACIDAD_MENOR_A_OCUPADAS");
        verify(capacidadRepository, never()).eliminarPorVuelo(any());
    }

    private static ConfigurarCabinasRequest solicitud(CapacidadCabinaItemDTO... items) {
        return new ConfigurarCabinasRequest(List.of(items));
    }

    private static CapacidadCabinaItemDTO item(String clase, int capacidad) {
        return new CapacidadCabinaItemDTO(clase, capacidad);
    }
}
