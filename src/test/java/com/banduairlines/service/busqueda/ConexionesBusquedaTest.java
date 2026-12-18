package com.banduairlines.service.busqueda;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banduairlines.dto.busqueda.ItinerarioVueloResponse;
import com.banduairlines.dto.busqueda.TramoVueloResponse;
import com.banduairlines.model.Aeropuerto;
import com.banduairlines.model.Avion;
import com.banduairlines.model.Ruta;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.enums.EstadoVuelo;
import com.banduairlines.repository.AsientoRepository;
import com.banduairlines.repository.AvionRepository;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.DisponibilidadBusquedaRepository;
import com.banduairlines.repository.RutaRepository;
import com.banduairlines.repository.TarifaVueloRepository;
import com.banduairlines.repository.VueloRepository;
import com.banduairlines.service.impl.BusquedaVueloServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConexionesBusquedaTest {

    private static final LocalDate FECHA = LocalDate.of(2027, 1, 10);

    @Mock private VueloRepository vueloRepository;
    @Mock private TarifaVueloRepository tarifaVueloRepository;
    @Mock private AsientoRepository asientoRepository;
    @Mock private BoletoRepository boletoRepository;
    @Mock private RutaRepository rutaRepository;
    @Mock private AvionRepository avionRepository;
    @Mock private DisponibilidadBusquedaRepository disponibilidadRepository;

    // @InjectMocks para que el test no dependa de la lista exacta de dependencias del servicio.
    @InjectMocks
    private BusquedaVueloServiceImpl servicio;
    private final Aeropuerto temuco = aeropuerto("ZCO");
    private final Aeropuerto santiago = aeropuerto("SCL");
    private final Aeropuerto concepcion = aeropuerto("CCP");
    private final Aeropuerto puertoMontt = aeropuerto("PMC");

    @BeforeEach
    void preparar() {
        lenient().when(vueloRepository.buscarVuelosDirectos(anyString(), anyString(), any(), any(), any())).thenReturn(List.of());
    }

    @Test
    void soloArmaConexionesConEsperaEntre45MinutosY24Horas() {
        Vuelo llegaASantiago = vuelo("BA100", temuco, santiago, FECHA.atTime(8, 0), FECHA.atTime(9, 0));
        when(vueloRepository.buscarPrimerosTramosParaConexion(anyString(), anyString(), any(), any(), any()))
                .thenReturn(List.of(llegaASantiago));
        when(vueloRepository.buscarSegundosTramosParaConexion(anyString(), anyString(), any(), any(), any()))
                .thenReturn(List.of(
                        vuelo("BA201", santiago, puertoMontt, FECHA.atTime(9, 30), FECHA.atTime(11, 0)),   // 30 min
                        vuelo("BA202", santiago, puertoMontt, FECHA.atTime(9, 45), FECHA.atTime(11, 15)),  // 45 min
                        vuelo("BA203", santiago, puertoMontt, FECHA.atTime(14, 0), FECHA.atTime(15, 30)),  // 5 h
                        vuelo("BA204", santiago, puertoMontt, FECHA.plusDays(1).atTime(9, 0),
                                FECHA.plusDays(1).atTime(10, 30)),                                         // 24 h
                        vuelo("BA205", santiago, puertoMontt, FECHA.plusDays(1).atTime(9, 1),
                                FECHA.plusDays(1).atTime(10, 31)),                                         // 24 h 1 min
                        vuelo("BA206", santiago, puertoMontt, FECHA.plusDays(103).atTime(9, 0),
                                FECHA.plusDays(103).atTime(10, 30)),                                       // 103 días
                        vuelo("BA207", concepcion, puertoMontt, FECHA.atTime(11, 0), FECHA.atTime(12, 0)))); // otro aeropuerto

        List<ItinerarioVueloResponse> itinerarios = servicio.obtenerAlternativasItinerario("ZCO", "PMC", FECHA);

        assertThat(itinerarios).extracting(i -> i.tramos().get(1)).extracting(TramoVueloResponse::codigoVuelo)
                .containsExactly("BA202", "BA203", "BA204");
        assertThat(itinerarios).extracting(ItinerarioVueloResponse::tiempoEscalaMinutos)
                .containsExactly(45L, 300L, 1440L);
    }

    @Test
    void consultaSegundosTramosSoloDentroDeLaVentanaDeEspera() {
        when(vueloRepository.buscarPrimerosTramosParaConexion(anyString(), anyString(), any(), any(), any()))
                .thenReturn(List.of(
                        vuelo("BA100", temuco, santiago, FECHA.atTime(8, 0), FECHA.atTime(9, 0)),
                        vuelo("BA101", temuco, santiago, FECHA.atTime(18, 0), FECHA.atTime(19, 0))));
        when(vueloRepository.buscarSegundosTramosParaConexion(anyString(), anyString(), any(), any(), any()))
                .thenReturn(List.of());

        servicio.obtenerAlternativasItinerario("ZCO", "PMC", FECHA);

        verify(vueloRepository).buscarSegundosTramosParaConexion(eq("ZCO"), eq("PMC"),
                eq(FECHA.atTime(9, 45)), eq(FECHA.plusDays(1).atTime(19, 0)), any());
    }

    @Test
    void reglasConexionIncluyeLosLimites() {
        LocalDateTime llegada = FECHA.atTime(9, 0);
        assertThat(ReglasConexion.esEsperaValida(llegada, llegada.plusMinutes(44))).isFalse();
        assertThat(ReglasConexion.esEsperaValida(llegada, llegada.plusMinutes(45))).isTrue();
        assertThat(ReglasConexion.esEsperaValida(llegada, llegada.plusHours(24))).isTrue();
        assertThat(ReglasConexion.esEsperaValida(llegada, llegada.plusHours(24).plusMinutes(1))).isFalse();
        assertThat(ReglasConexion.esEsperaValida(llegada, llegada.minusHours(1))).isFalse();
    }

    private static Aeropuerto aeropuerto(String iata) {
        return Aeropuerto.builder().codigoIata(iata).ciudad(iata).nombre(iata).build();
    }

    private static Vuelo vuelo(String codigo, Aeropuerto origen, Aeropuerto destino,
                               LocalDateTime salida, LocalDateTime llegada) {
        Ruta ruta = Ruta.builder().origen(origen).destino(destino).activa(true).build();
        return Vuelo.builder()
                .codigoVuelo(codigo)
                .ruta(ruta)
                .aeronave(Avion.builder().modelo("A320").build())
                .salidaProgramada(salida)
                .llegadaProgramada(llegada)
                .estado(EstadoVuelo.PROGRAMADO)
                .build();
    }
}
