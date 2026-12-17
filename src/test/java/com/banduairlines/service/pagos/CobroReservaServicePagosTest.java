package com.banduairlines.service.pagos;

import com.banduairlines.dto.pagos.PagoIniciadoResponse;
import com.banduairlines.exception.ServicioExternoException;
import com.banduairlines.model.Pago;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.enums.EstadoPago;
import com.banduairlines.repository.PagoRepository;
import com.banduairlines.service.reserva.CobroReservaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CobroReservaServicePagosTest {

    @Mock
    private PagoService pagoService;
    @Mock
    private PagoRepository pagoRepository;

    private CobroReservaServicePagos cobro;
    private final Reserva reserva = Reserva.builder().id(7L).codigoReserva("K7QX2M").build();

    @BeforeEach
    void setUp() {
        cobro = new CobroReservaServicePagos(pagoService, pagoRepository);
    }

    private PagoIniciadoResponse respuesta(Integer monto, String url) {
        return new PagoIniciadoResponse(15L, "K7QX2M", EstadoPago.PENDIENTE, url, monto, Instant.now().plusSeconds(600));
    }

    @Test
    void iniciarCobro_devuelveElPagoYLaUrlDeFlow() {
        when(pagoService.iniciarPagoReserva(7L))
                .thenReturn(respuesta(119000, "https://sandbox.flow.cl/app/web/pay.php?token=abc"));

        CobroReservaService.CobroIniciado resultado = cobro.iniciarCobro(reserva, 119000L, "a@b.cl");

        assertEquals("15", resultado.pagoId());
        assertEquals("https://sandbox.flow.cl/app/web/pay.php?token=abc", resultado.urlPago());
    }

    @Test
    void iniciarCobro_siElMontoNoCoincideConElTotalConfirmado_lanzaServicioExterno() {
        when(pagoService.iniciarPagoReserva(7L))
                .thenReturn(respuesta(120000, "https://sandbox.flow.cl/app/web/pay.php?token=abc"));

        ServicioExternoException error = assertThrows(ServicioExternoException.class,
                () -> cobro.iniciarCobro(reserva, 119000L, "a@b.cl"));
        assertTrue(error.getMessage().contains("no coincide"));
    }

    @Test
    void iniciarCobro_sinUrlDeFlow_lanzaServicioExterno() {
        when(pagoService.iniciarPagoReserva(7L)).thenReturn(respuesta(119000, " "));

        assertThrows(ServicioExternoException.class, () -> cobro.iniciarCobro(reserva, 119000L, "a@b.cl"));
    }

    @Test
    void iniciarCobro_propagaLaFallaDeFlow() {
        when(pagoService.iniciarPagoReserva(7L)).thenThrow(new ServicioExternoException("Flow caído"));

        assertThrows(ServicioExternoException.class, () -> cobro.iniciarCobro(reserva, 119000L, "a@b.cl"));
    }

    @Test
    void tieneCobroIniciado_esVerdaderoSiLaReservaTienePagos() {
        when(pagoRepository.findByReservaIdOrderByCreatedAtDesc(7L))
                .thenReturn(List.of(Pago.builder().id(15L).estado(EstadoPago.RECHAZADO).build()));

        assertTrue(cobro.tieneCobroIniciado(7L));
    }

    @Test
    void tieneCobroIniciado_esFalsoSinPagos() {
        when(pagoRepository.findByReservaIdOrderByCreatedAtDesc(7L)).thenReturn(List.of());

        assertFalse(cobro.tieneCobroIniciado(7L));
    }
}
