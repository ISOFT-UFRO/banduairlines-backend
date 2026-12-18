package com.banduairlines.service.checkin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banduairlines.dto.checkin.ItinerarioDTO;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.model.Aeropuerto;
import com.banduairlines.model.Boleto;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.Ruta;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.enums.EstadoVuelo;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.ReservaRepository;
import com.banduairlines.security.UsuarioActual;
import com.banduairlines.service.tracking.EstadoOperacional;
import com.banduairlines.service.tracking.EstadoOperacionalConsulta;

@ExtendWith(MockitoExtension.class)
class CheckinItinerarioServiceTest {

    private static final String PNR = "ABC123";
    private static final String APELLIDO = "Soto";
    private static final long USUARIO_ID = 7L;
    private static final LocalDateTime AHORA = LocalDateTime.now();

    @Mock private ReservaRepository reservaRepository;
    @Mock private BoletoRepository boletoRepository;
    @Mock private EstadoOperacionalConsulta estadosTracking;
    @Mock private CheckinService checkinService;
    @Mock private UsuarioActual usuarioActual;

    private CheckinItinerarioService service;
    private final Reserva reserva = Reserva.builder().id(1L).codigoReserva(PNR).build();

    @BeforeEach
    void setUp() {
        service = new CheckinItinerarioService(
                reservaRepository, boletoRepository, estadosTracking, checkinService, usuarioActual);
    }

    @Test
    void invitado_usaElEstadoYElRetrasoDeTracking() {
        reservaDeInvitado(vuelo(10L, AHORA.plusHours(5)), vuelo(11L, AHORA.plusHours(9)));
        estados(Map.of(
                10L, new EstadoOperacional(EstadoVuelo.CANCELADO, 0, AHORA),
                11L, new EstadoOperacional(EstadoVuelo.RETRASADO, 45, AHORA)));

        List<ItinerarioDTO> itinerario = service.consultarItinerario(PNR, APELLIDO);

        assertThat(itinerario).extracting(ItinerarioDTO::estado)
                .containsExactly(EstadoVuelo.CANCELADO, EstadoVuelo.RETRASADO);
        assertThat(itinerario).extracting(ItinerarioDTO::retrasoMinutos).containsExactly(0, 45);
    }

    @Test
    void invitado_sinSeguimientoUsaElEstadoDelVueloSinRetraso() {
        reservaDeInvitado(vuelo(10L, AHORA.plusHours(5)));
        estados(Map.of());

        assertThat(service.consultarItinerario(PNR, APELLIDO)).singleElement().satisfies(tramo -> {
            assertThat(tramo.estado()).isEqualTo(EstadoVuelo.PROGRAMADO);
            assertThat(tramo.retrasoMinutos()).isZero();
        });
    }

    @Test
    void invitado_conApellidoIncorrectoNoEncuentraLaReserva() {
        when(reservaRepository.findByCodigoReserva(PNR)).thenReturn(Optional.of(reserva));
        when(checkinService.verificarApellidos(reserva, APELLIDO)).thenReturn(false);

        assertThatThrownBy(() -> service.consultarItinerario(PNR, APELLIDO))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void usuario_incluyeLosVuelosQueYaSalieronEnOrdenDeSalida() {
        reservaDeUsuario(
                vuelo(12L, AHORA.plusDays(3)),
                vuelo(10L, AHORA.minusDays(1)),
                vuelo(11L, AHORA.minusHours(1)));
        estados(Map.of(
                10L, new EstadoOperacional(EstadoVuelo.ATERRIZADO, 0, AHORA),
                11L, new EstadoOperacional(EstadoVuelo.EN_VUELO, 20, AHORA)));

        List<ItinerarioDTO> itinerario = service.consultarItinerarioUsuarioActual();

        assertThat(itinerario).extracting(ItinerarioDTO::codigoVuelo).containsExactly("BA10", "BA11", "BA12");
        assertThat(itinerario).extracting(ItinerarioDTO::estado)
                .containsExactly(EstadoVuelo.ATERRIZADO, EstadoVuelo.EN_VUELO, EstadoVuelo.PROGRAMADO);
        assertThat(itinerario).extracting(ItinerarioDTO::retrasoMinutos).containsExactly(0, 20, 0);
    }

    @Test
    void usuario_noRepiteElVueloDeVariosPasajeros() {
        Vuelo vuelo = vuelo(10L, AHORA.plusHours(5));
        reservaDeUsuario(vuelo, vuelo);
        estados(Map.of());

        assertThat(service.consultarItinerarioUsuarioActual()).hasSize(1);
    }

    @Test
    void usuario_sinReservasDevuelveListaVacia() {
        when(usuarioActual.exigirId()).thenReturn(USUARIO_ID);
        when(reservaRepository.findByUsuarioId(USUARIO_ID)).thenReturn(List.of());

        assertThat(service.consultarItinerarioUsuarioActual()).isEmpty();
    }

    private void reservaDeInvitado(Vuelo... vuelos) {
        when(reservaRepository.findByCodigoReserva(PNR)).thenReturn(Optional.of(reserva));
        when(checkinService.verificarApellidos(reserva, APELLIDO)).thenReturn(true);
        when(boletoRepository.findByReserva_IdOrderByOrdenTramoAscIdAsc(1L)).thenReturn(boletos(vuelos));
    }

    private void reservaDeUsuario(Vuelo... vuelos) {
        when(usuarioActual.exigirId()).thenReturn(USUARIO_ID);
        when(reservaRepository.findByUsuarioId(USUARIO_ID)).thenReturn(List.of(reserva));
        when(boletoRepository.findByReserva(reserva)).thenReturn(boletos(vuelos));
    }

    private void estados(Map<Long, EstadoOperacional> estados) {
        when(estadosTracking.estadosDeVuelos(anyCollection())).thenReturn(estados);
    }

    private List<Boleto> boletos(Vuelo... vuelos) {
        return List.of(vuelos).stream()
                .map(vuelo -> Boleto.builder().reserva(reserva).vueloId(vuelo).build())
                .toList();
    }

    private static Vuelo vuelo(Long id, LocalDateTime salida) {
        Ruta ruta = Ruta.builder()
                .origen(Aeropuerto.builder().codigoIata("ZCO").build())
                .destino(Aeropuerto.builder().codigoIata("SCL").build())
                .build();
        return Vuelo.builder()
                .id(id)
                .codigoVuelo("BA" + id)
                .ruta(ruta)
                .salidaProgramada(salida)
                .llegadaProgramada(salida.plusHours(1))
                .estado(EstadoVuelo.PROGRAMADO)
                .build();
    }
}
