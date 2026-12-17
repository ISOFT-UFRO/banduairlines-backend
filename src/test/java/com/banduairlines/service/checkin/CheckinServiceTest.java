package com.banduairlines.service.checkin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.banduairlines.dto.checkin.CheckinPasajeroDto;
import com.banduairlines.dto.checkin.PasajeroCheckinResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.Boleto;
import com.banduairlines.model.Pasajero;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.TarjetaEmbarque;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.enums.EstadoReserva;
import com.banduairlines.model.enums.EstadoVuelo;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.PasajeroRepository;
import com.banduairlines.repository.ReservaRepository;
import com.banduairlines.repository.TarjetaEmbarqueRepository;
import com.banduairlines.service.tracking.EstadoOperacional;
import com.banduairlines.service.tracking.EstadoOperacionalConsulta;

@ExtendWith(MockitoExtension.class)
class CheckinServiceTest {

    // Hora de Chile, como los vuelos; el reloj del servidor está en UTC (12:00 en Santiago = 15:00 UTC)
    private static final ZoneId SANTIAGO = ZoneId.of("America/Santiago");
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 10, 12, 0);

    @Mock private BoletoRepository boletoRepository;
    @Mock private ReservaRepository reservaRepository;
    @Mock private PasajeroRepository pasajeroRepository;
    @Mock private TarjetaEmbarqueRepository tarjetaEmbarqueRepository;
    @Mock private EstadoOperacionalConsulta estadosTracking;

    private CheckinService service;
    private final Reserva reserva = Reserva.builder().id(1L).estado(EstadoReserva.CONFIRMADA).build();
    private final Pasajero ana = Pasajero.builder().id(1L).nombre("Ana").apellido("Soto").build();
    private final Pasajero luis = Pasajero.builder().id(2L).nombre("Luis").apellido("Soto").build();
    private final List<Boleto> boletos = new ArrayList<>();
    private final List<TarjetaEmbarque> tarjetas = new ArrayList<>();

    @BeforeEach
    void setUp() {
        service = new CheckinService(boletoRepository, reservaRepository, pasajeroRepository,
                tarjetaEmbarqueRepository, estadosTracking, Clock.systemUTC());
        usarHora(AHORA);
        lenient().when(estadosTracking.estadosDeVuelos(anyCollection())).thenReturn(Map.of());
        lenient().when(boletoRepository.findByReserva_IdOrderByOrdenTramoAscIdAsc(1L)).thenReturn(boletos);
        lenient().when(tarjetaEmbarqueRepository.findByBoletoReserva(reserva)).thenReturn(tarjetas);
        lenient().when(tarjetaEmbarqueRepository.existsByBoleto_Reserva_IdAndBoleto_VueloId(eq(1L), any()))
                .thenAnswer(llamada -> tarjetas.stream()
                        .anyMatch(tarjeta -> tarjeta.getBoleto().getVueloId() == llamada.getArgument(1)));
        lenient().when(boletoRepository.findByPasajeroId(any())).thenAnswer(llamada -> boletos.stream()
                .filter(boleto -> boleto.getPasajeroId() == llamada.getArgument(0)).toList());
        lenient().when(pasajeroRepository.findByReservaId(1L)).thenReturn(List.of(ana, luis));
    }

    @Test
    void listarPasajeros_antesDelCheckinLosMuestraPendientes() {
        vuelo(10L, AHORA.plusHours(5));

        assertThat(service.listarPasajeros(reserva)).containsExactly(
                new PasajeroCheckinResponse("Ana", "Soto", false),
                new PasajeroCheckinResponse("Luis", "Soto", false));
    }

    @Test
    void listarPasajeros_indicaQuienYaHizoCheckin() {
        vuelo(10L, AHORA.plusHours(5));
        hacerCheckin(boletos.get(0));

        assertThat(service.listarPasajeros(reserva)).containsExactly(
                new PasajeroCheckinResponse("Ana", "Soto", true),
                new PasajeroCheckinResponse("Luis", "Soto", false));
    }

    @Test
    void listarPasajeros_conElPrimerTramoListoMuestraElSiguienteHabilitado() {
        vuelo(10L, AHORA.plusHours(5));
        vuelo(11L, AHORA.plusHours(9));
        hacerCheckin(boletos.get(0));
        hacerCheckin(boletos.get(1));

        assertThat(service.listarPasajeros(reserva)).hasSize(2)
                .noneMatch(PasajeroCheckinResponse::checkIn);
    }

    @Test
    void listarPasajeros_conLaIdaYaVoladaNoArrastraSuCheckinAlRegreso() {
        vuelo(10L, AHORA.minusDays(3));
        vuelo(11L, AHORA.plusDays(10));
        hacerCheckin(boletos.get(0));

        assertThat(service.listarPasajeros(reserva)).hasSize(2)
                .noneMatch(PasajeroCheckinResponse::checkIn);
    }

    @Test
    void listarPasajeros_conElViajeTerminadoMuestraElUltimoVuelo() {
        vuelo(10L, AHORA.minusDays(3));
        hacerCheckin(boletos.get(0));

        assertThat(service.listarPasajeros(reserva)).extracting(PasajeroCheckinResponse::checkIn)
                .containsExactly(true, false);
    }

    @Test
    void periodo_seCalculaConLaHoraDeChileAunqueElServidorEsteEnUtc() {
        Vuelo vuelo = vuelo(10L, AHORA.plusHours(2));

        assertThat(service.estaEnPeriodoCheckin(vuelo)).isTrue();
        usarHora(AHORA.plusMinutes(60));
        assertThat(service.estaEnPeriodoCheckin(vuelo)).isTrue();
        usarHora(AHORA.plusMinutes(61));
        assertThat(service.estaEnPeriodoCheckin(vuelo)).isFalse();
        usarHora(AHORA.minusHours(46));
        assertThat(service.estaEnPeriodoCheckin(vuelo)).isTrue();
        usarHora(AHORA.minusHours(46).minusMinutes(1));
        assertThat(service.estaEnPeriodoCheckin(vuelo)).isFalse();
    }

    @Test
    void checkin_rechazaUnVueloCanceladoPorTracking() {
        Vuelo vuelo = vuelo(10L, AHORA.plusHours(5));
        cancelar(vuelo);

        assertThatThrownBy(() -> service.realizarCheckin(
                new CheckinPasajeroDto[] {new CheckinPasajeroDto("Ana", "Soto")}, reserva, vuelo))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("cancelado");
    }

    @Test
    void buscarVuelo_saltaElVueloCanceladoSiHayOtroHabilitado() {
        Vuelo cancelado = vuelo(10L, AHORA.plusHours(5));
        Vuelo siguiente = vuelo(11L, AHORA.plusHours(9));
        cancelar(cancelado);

        assertThat(service.buscarVueloEnPeriodoCheckin(reserva)).isSameAs(siguiente);
    }

    @Test
    void buscarVuelo_siTodosEstanCanceladosDevuelveElPrimeroParaInformarElMotivo() {
        Vuelo cancelado = vuelo(10L, AHORA.plusHours(5));
        cancelar(cancelado);

        assertThat(service.buscarVueloEnPeriodoCheckin(reserva)).isSameAs(cancelado);
    }

    @Test
    void listarPasajeros_sinBoletosDevuelveListaVacia() {
        assertThat(service.listarPasajeros(reserva)).isEmpty();
    }

    // Agrega un vuelo con un boleto para Ana y otro para Luis
    private Vuelo vuelo(Long id, LocalDateTime salida) {
        Vuelo vuelo = Vuelo.builder().id(id).salidaProgramada(salida).estado(EstadoVuelo.PROGRAMADO).build();
        for (Pasajero pasajero : List.of(ana, luis)) {
            boletos.add(Boleto.builder()
                    .id(boletos.size() + 100L)
                    .reserva(reserva)
                    .pasajeroId(pasajero)
                    .vueloId(vuelo)
                    .build());
        }
        return vuelo;
    }

    private void usarHora(LocalDateTime horaChile) {
        ReflectionTestUtils.setField(service, "clock",
                Clock.fixed(horaChile.atZone(SANTIAGO).toInstant(), java.time.ZoneOffset.UTC));
    }

    private void cancelar(Vuelo vuelo) {
        lenient().when(estadosTracking.estadosDeVuelos(List.of(vuelo.getId())))
                .thenReturn(Map.of(vuelo.getId(), new EstadoOperacional(EstadoVuelo.CANCELADO, 0, AHORA)));
    }

    private void hacerCheckin(Boleto boleto) {
        tarjetas.add(new TarjetaEmbarque(boleto.getId(), boleto, "CODIGO123456", null, AHORA));
    }
}
