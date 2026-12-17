package com.banduairlines.service.checkin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banduairlines.dto.checkin.PeticionReservaResponse;
import com.banduairlines.model.Aeropuerto;
import com.banduairlines.model.Boleto;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.Ruta;
import com.banduairlines.model.TarjetaEmbarque;
import com.banduairlines.model.Usuario;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.enums.EstadoReserva;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.ReservaRepository;
import com.banduairlines.repository.TarjetaEmbarqueRepository;
import com.banduairlines.security.UsuarioActual;

@ExtendWith(MockitoExtension.class)
class ReservasServiceTest {

    private static final long USUARIO_ID = 7L;

    @Mock private ReservaRepository reservaRepository;
    @Mock private BoletoRepository boletoRepository;
    @Mock private TarjetaEmbarqueRepository tarjetaEmbarqueRepository;
    @Mock private UsuarioActual usuarioActual;
    @Mock private CheckinService checkinService;

    private ReservasService service;
    private final Reserva reserva = Reserva.builder()
            .id(1L)
            .codigoReserva("ABC123")
            .estado(EstadoReserva.CONFIRMADA)
            .usuario(Usuario.builder().nombre("Ana").apellido("Soto").build())
            .build();

    @BeforeEach
    void setUp() {
        service = new ReservasService(reservaRepository, boletoRepository, tarjetaEmbarqueRepository, usuarioActual, checkinService);
        lenient().when(checkinService.estaEnPeriodoCheckin(any())).thenAnswer(llamada -> {
            LocalDateTime salida = llamada.<Vuelo>getArgument(0).getSalidaProgramada();
            return salida.isBefore(LocalDateTime.now().plusHours(48));
        });
        when(usuarioActual.exigirId()).thenReturn(USUARIO_ID);
        when(reservaRepository.findByUsuarioId(USUARIO_ID)).thenReturn(List.of(reserva));
    }

    @Test
    void checkin_siLoHizoOtraReservaDelMismoVueloSigueDisponible() {
        Vuelo vuelo = reservaConVuelo(LocalDateTime.now().plusHours(5));
        // El vuelo ya tiene una tarjeta de embarque, pero de la reserva 2
        lenient().when(tarjetaEmbarqueRepository.findByBoletoVueloId(vuelo)).thenReturn(List.of(new TarjetaEmbarque()));
        lenient().when(tarjetaEmbarqueRepository.existsByBoleto_Reserva_IdAndBoleto_VueloId(2L, vuelo)).thenReturn(true);

        assertThat(estadoCheckin()).isEqualTo("DISPONIBLE");
    }

    @Test
    void checkin_siLoHizoEstaReservaApareceRealizado() {
        Vuelo vuelo = reservaConVuelo(LocalDateTime.now().plusHours(5));
        when(tarjetaEmbarqueRepository.existsByBoleto_Reserva_IdAndBoleto_VueloId(1L, vuelo)).thenReturn(true);

        assertThat(estadoCheckin()).isEqualTo("REALIZADO");
    }

    @Test
    void checkin_fueraDelPeriodoNoEstaDisponible() {
        reservaConVuelo(LocalDateTime.now().plusDays(10));

        assertThat(estadoCheckin()).isEqualTo("NO_DISPONIBLE");
    }

    @ParameterizedTest
    @EnumSource(value = EstadoReserva.class, names = {"CANCELADA", "PENDIENTE_PAGO"})
    void checkin_siLaReservaNoEstaConfirmadaNoEstaDisponible(EstadoReserva estado) {
        Vuelo vuelo = reservaConVuelo(LocalDateTime.now().plusHours(5));
        reserva.setEstado(estado);
        // Tampoco aparece REALIZADO si alcanzó a hacer el check-in antes de cancelar
        lenient().when(tarjetaEmbarqueRepository.existsByBoleto_Reserva_IdAndBoleto_VueloId(1L, vuelo)).thenReturn(true);

        assertThat(estadoCheckin()).isEqualTo("NO_DISPONIBLE");
    }

    @Test
    void checkin_siTrackingCanceloElVueloNoEstaDisponible() {
        Vuelo vuelo = reservaConVuelo(LocalDateTime.now().plusHours(5));
        when(checkinService.estaCancelado(vuelo)).thenReturn(true);

        assertThat(estadoCheckin()).isEqualTo("NO_DISPONIBLE");
    }

    private String estadoCheckin() {
        List<PeticionReservaResponse> reservas = service.getReservasUsuarioRegistrado();
        assertThat(reservas).hasSize(1);
        return reservas.get(0).checkIn();
    }

    private Vuelo reservaConVuelo(LocalDateTime salida) {
        Ruta ruta = Ruta.builder().destino(Aeropuerto.builder().pais("Chile").build()).build();
        Vuelo vuelo = Vuelo.builder().id(10L).ruta(ruta).salidaProgramada(salida).build();
        when(boletoRepository.findByReserva(reserva))
                .thenReturn(List.of(Boleto.builder().reserva(reserva).vueloId(vuelo).build()));
        return vuelo;
    }
}
