package com.banduairlines.service.busqueda;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banduairlines.dto.busqueda.ClaseCabinaDisponibilidadResponse;
import com.banduairlines.model.Avion;
import com.banduairlines.model.CapacidadCabinaVuelo;
import com.banduairlines.model.PackTarifario;
import com.banduairlines.model.Ruta;
import com.banduairlines.model.TarifaVuelo;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.enums.ClaseCabina;
import com.banduairlines.model.enums.EstadoVuelo;
import com.banduairlines.repository.AsientoRepository;
import com.banduairlines.repository.AvionRepository;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.CapacidadCabinaVueloRepository;
import com.banduairlines.repository.DisponibilidadBusquedaRepository;
import com.banduairlines.repository.RutaRepository;
import com.banduairlines.repository.TarifaVueloRepository;
import com.banduairlines.repository.VueloRepository;
import com.banduairlines.service.impl.BusquedaVueloServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BusquedaVueloCapacidadCabinaTest {

    @Mock private VueloRepository vueloRepository;
    @Mock private TarifaVueloRepository tarifaVueloRepository;
    @Mock private AsientoRepository asientoRepository;
    @Mock private BoletoRepository boletoRepository;
    @Mock private RutaRepository rutaRepository;
    @Mock private AvionRepository avionRepository;
    @Mock private DisponibilidadBusquedaRepository disponibilidadRepository;
    @Mock private CapacidadCabinaVueloRepository capacidadRepository;

    private BusquedaVueloServiceImpl servicio;
    private Vuelo vuelo;

    @BeforeEach
    void preparar() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-17T12:00:00Z"), ZoneOffset.UTC);
        servicio = new BusquedaVueloServiceImpl(vueloRepository, tarifaVueloRepository, asientoRepository,
                boletoRepository, rutaRepository, avionRepository, disponibilidadRepository, capacidadRepository, clock);
        vuelo = Vuelo.builder()
                .id(7L)
                .codigoVuelo("BA100")
                .aeronave(Avion.builder().id(3L).build())
                .ruta(Ruta.builder().activa(true).build())
                .salidaProgramada(LocalDateTime.of(2027, 1, 10, 8, 0))
                .llegadaProgramada(LocalDateTime.of(2027, 1, 10, 10, 0))
                .estado(EstadoVuelo.PROGRAMADO)
                .build();
        when(vueloRepository.findByIdConDetalles(7L)).thenReturn(Optional.of(vuelo));
        when(tarifaVueloRepository.buscarTarifasActivasPorVuelo(7L)).thenReturn(List.of(
                tarifa(ClaseCabina.ECONOMY, "Basic", "50000"),
                tarifa(ClaseCabina.BUSINESS, "Full", "300000")));
        lenient().when(disponibilidadRepository.contarPlazasOcupadas(eq(7L), any(), any())).thenReturn(4L);
    }

    @Test
    void usaLaCapacidadConfiguradaParaElVuelo() {
        when(capacidadRepository.findByVueloId(7L)).thenReturn(List.of(
                capacidad(ClaseCabina.ECONOMY, 90),
                capacidad(ClaseCabina.BUSINESS, 0)));

        List<ClaseCabinaDisponibilidadResponse> cabinas = servicio.obtenerClasesCabinaDisponibles(7L, 2);

        assertThat(cabinas).extracting(ClaseCabinaDisponibilidadResponse::claseCabina,
                        ClaseCabinaDisponibilidadResponse::capacidadTotal,
                        ClaseCabinaDisponibilidadResponse::asientosDisponibles,
                        ClaseCabinaDisponibilidadResponse::disponible)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("ECONOMY", 90, 86, true),
                        org.assertj.core.groups.Tuple.tuple("BUSINESS", 0, 0, false));
        verify(asientoRepository, never()).contarPorAeronaveYClaseCabina(any(), any());
    }

    @Test
    void sinConfiguracionUsaLosAsientosDeLaAeronave() {
        when(capacidadRepository.findByVueloId(7L)).thenReturn(List.of());
        when(asientoRepository.contarPorAeronaveYClaseCabina(3L, ClaseCabina.ECONOMY)).thenReturn(150L);
        when(asientoRepository.contarPorAeronaveYClaseCabina(3L, ClaseCabina.BUSINESS)).thenReturn(12L);

        List<ClaseCabinaDisponibilidadResponse> cabinas = servicio.obtenerClasesCabinaDisponibles(7L, 1);

        assertThat(cabinas).extracting(ClaseCabinaDisponibilidadResponse::capacidadTotal)
                .containsExactly(150, 12);
    }

    private TarifaVuelo tarifa(ClaseCabina clase, String pack, String precio) {
        return TarifaVuelo.builder()
                .vuelo(vuelo)
                .claseCabina(clase)
                .pack(PackTarifario.builder().nombre(pack).build())
                .precio(new BigDecimal(precio))
                .build();
    }

    private CapacidadCabinaVuelo capacidad(ClaseCabina clase, int valor) {
        return CapacidadCabinaVuelo.builder().vuelo(vuelo).claseCabina(clase).capacidad(valor).build();
    }
}
