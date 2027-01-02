package com.banduairlines.service.pagos;

import com.banduairlines.dto.pagos.IniciarPagoRequest;
import com.banduairlines.dto.pagos.PagoIniciadoResponse;
import com.banduairlines.model.Reserva;
import com.banduairlines.repository.PagoRepository;
import com.banduairlines.service.reserva.CobroReservaService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Implementación real de {@link CobroReservaService} provista por el módulo PAGOS.
 * Reemplaza a CobroReservaServiceProvisional para conectar POST /api/v1/reservas/{id}/pago con Flow.
 */
@Service
public class CobroReservaServiceImpl implements CobroReservaService {

    private final PagoService pagoService;
    private final PagoRepository pagoRepository;
    private final String serviceKey;

    public CobroReservaServiceImpl(
            PagoService pagoService,
            PagoRepository pagoRepository,
            @Value("${bandu.internas.service-key:clave_compartida_reservas}") String serviceKey
    ) {
        this.pagoService = pagoService;
        this.pagoRepository = pagoRepository;
        this.serviceKey = serviceKey;
    }

    @Override
    public CobroIniciado iniciarCobro(Reserva reserva, long montoCLP, String correo) {
        PagoIniciadoResponse respuesta = pagoService.iniciarPago(
                new IniciarPagoRequest(reserva.getId()),
                serviceKey
        );
        return new CobroIniciado(String.valueOf(respuesta.pagoId()), respuesta.urlPago());
    }

    @Override
    public boolean tieneCobroIniciado(Long reservaId) {
        return !pagoRepository.findByReservaIdOrderByCreatedAtDesc(reservaId).isEmpty();
    }
}
