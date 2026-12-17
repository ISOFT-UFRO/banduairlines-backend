package com.banduairlines.service.pagos;

import org.springframework.stereotype.Service;

import com.banduairlines.dto.pagos.PagoIniciadoResponse;
import com.banduairlines.exception.ServicioExternoException;
import com.banduairlines.model.Reserva;
import com.banduairlines.repository.PagoRepository;
import com.banduairlines.service.reserva.CobroReservaService;

/**
 * Implementación de PAGOS del contrato que RESERVA usa para cobrar (reemplaza a CobroReservaServiceProvisional).
 *
 * Corre dentro de la transacción de RESERVA (POST /reservas/{id}/pago): RESERVA ya guardó el total vigente y
 * el expiraEn, y PAGOS los lee para crear la orden en Flow. Si Flow falla se lanza ServicioExternoException y
 * se revierte todo, incluido el Pago PENDIENTE recién creado.
 */
@Service
public class CobroReservaServicePagos implements CobroReservaService {

    private final PagoService pagoService;
    private final PagoRepository pagoRepository;

    public CobroReservaServicePagos(PagoService pagoService, PagoRepository pagoRepository) {
        this.pagoService = pagoService;
        this.pagoRepository = pagoRepository;
    }

    /**
     * El correo de contacto y el monto los lee PAGOS de la propia reserva; el monto recibido se usa para
     * comprobar que se cobre exactamente el total que el pasajero confirmó.
     */
    @Override
    public CobroIniciado iniciarCobro(Reserva reserva, long montoCLP, String correo) {
        PagoIniciadoResponse pago = pagoService.iniciarPagoReserva(reserva.getId());

        if (pago.montoCLP() == null || pago.montoCLP().longValue() != montoCLP) {
            throw new ServicioExternoException("El monto del cobro (" + pago.montoCLP()
                    + " CLP) no coincide con el total de la reserva (" + montoCLP + " CLP)")
                    .conCodigo("MONTO_INVALIDO");
        }
        if (pago.urlPago() == null || pago.urlPago().isBlank()) {
            throw new ServicioExternoException("Flow no entregó la URL de pago");
        }
        return new CobroIniciado(String.valueOf(pago.pagoId()), pago.urlPago());
    }

    @Override
    public boolean tieneCobroIniciado(Long reservaId) {
        return !pagoRepository.findByReservaIdOrderByCreatedAtDesc(reservaId).isEmpty();
    }
}
