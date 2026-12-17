package com.banduairlines.service.checkin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banduairlines.dto.checkin.PasajeroCheckinResponse;
import com.banduairlines.model.Boleto;
import com.banduairlines.model.Pasajero;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.TarjetaEmbarque;
import com.banduairlines.model.Vuelo;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.PasajeroRepository;
import com.banduairlines.repository.ReservaRepository;
import com.banduairlines.repository.TarjetaEmbarqueRepository;

@ExtendWith(MockitoExtension.class)
class CheckinServiceTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 10, 12, 0);

    @Mock private BoletoRepository boletoRepository;
    @Mock private ReservaRepository reservaRepository;
    @Mock private PasajeroRepository pasajeroRepository;
    @Mock private TarjetaEmbarqueRepository tarjetaEmbarqueRepository;

    private CheckinService service;
    private final Reserva reserva = Reserva.builder().id(1L).build();
    private final Pasajero ana = Pasajero.builder().id(1L).nombre("Ana").apellido("Soto").build();
    private final Pasajero luis = Pasajero.builder().id(2L).nombre("Luis").apellido("Soto").build();
    private final List<Boleto> boletos = new ArrayList<>();
    private final List<TarjetaEmbarque> tarjetas = new ArrayList<>();

    @BeforeEach
    void setUp() {
        service = new CheckinService(boletoRepository, reservaRepository, pasajeroRepository,
                tarjetaEmbarqueRepository, Clock.fixed(AHORA.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
        lenient().when(boletoRepository.findByReserva_IdOrderByOrdenTramoAscIdAsc(1L)).thenReturn(boletos);
        lenient().when(tarjetaEmbarqueRepository.findByBoletoReserva(reserva)).thenReturn(tarjetas);
        lenient().when(tarjetaEmbarqueRepository.existsByBoleto_Reserva_IdAndBoleto_VueloId(eq(1L), any()))
                .thenAnswer(llamada -> tarjetas.stream()
                        .anyMatch(tarjeta -> tarjeta.getBoleto().getVueloId() == llamada.getArgument(1)));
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
    void listarPasajeros_sinBoletosDevuelveListaVacia() {
        assertThat(service.listarPasajeros(reserva)).isEmpty();
    }

    // Agrega un vuelo con un boleto para Ana y otro para Luis
    private void vuelo(Long id, LocalDateTime salida) {
        Vuelo vuelo = Vuelo.builder().id(id).salidaProgramada(salida).build();
        for (Pasajero pasajero : List.of(ana, luis)) {
            boletos.add(Boleto.builder()
                    .id(boletos.size() + 100L)
                    .reserva(reserva)
                    .pasajeroId(pasajero)
                    .vueloId(vuelo)
                    .build());
        }
    }

    private void hacerCheckin(Boleto boleto) {
        tarjetas.add(new TarjetaEmbarque(boleto.getId(), boleto, "CODIGO123456", null, AHORA));
    }
}
