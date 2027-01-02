package com.banduairlines.service.impl;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.banduairlines.dto.reserva.ReservaCanceladaResponse;
import com.banduairlines.exception.ConflictoException;
import com.banduairlines.model.Boleto;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.enums.EstadoReserva;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.CatalogoReservaRepository;
import com.banduairlines.repository.ReservaRepository;
import com.banduairlines.service.reserva.AsientosReserva;
import com.banduairlines.service.reserva.CalculadoraTotalReserva;
import com.banduairlines.service.reserva.ReservaAcceso;
import com.banduairlines.service.reserva.ReservaCancelacionService;

@Service
@Transactional
public class ReservaCancelacionServiceImpl implements ReservaCancelacionService {

    private static final Logger log = LoggerFactory.getLogger(ReservaCancelacionServiceImpl.class);

    private final ReservaAcceso reservaAcceso;
    private final ReservaRepository reservaRepository;
    private final BoletoRepository boletoRepository;
    private final CatalogoReservaRepository catalogoReservaRepository;
    private final CalculadoraTotalReserva calculadora;

    public ReservaCancelacionServiceImpl(ReservaAcceso reservaAcceso, ReservaRepository reservaRepository,
                                         BoletoRepository boletoRepository,
                                         CatalogoReservaRepository catalogoReservaRepository,
                                         CalculadoraTotalReserva calculadora) {
        this.reservaAcceso = reservaAcceso;
        this.reservaRepository = reservaRepository;
        this.boletoRepository = boletoRepository;
        this.catalogoReservaRepository = catalogoReservaRepository;
        this.calculadora = calculadora;
    }

    /**
     * Una CONFIRMADA ya está pagada (su anulación es de Gestión del Viaje) y una CANCELADA no cambia:
     * 409 ESTADO_INVALIDO. Una PENDIENTE_PAGO se puede cancelar aunque su bloqueo ya haya vencido.
     */
    @Override
    public ReservaCanceladaResponse cancelar(Long reservaId, String compraToken) {
        // Bloquea la fila antes de leer su estado: así no pisa un pago que se esté confirmando al mismo tiempo.
        reservaRepository.findByIdForUpdate(reservaId);
        Reserva reserva = reservaAcceso.obtenerAutorizada(reservaId, compraToken);
        if (reserva.getEstado() == EstadoReserva.CONFIRMADA) {
            throw new ConflictoException("La reserva ya está confirmada; su cancelación se gestiona en Gestión del Viaje")
                    .conCodigo(ReservaAcceso.ESTADO_INVALIDO);
        }
        if (reserva.getEstado() == EstadoReserva.CANCELADA) {
            throw new ConflictoException("La reserva ya está cancelada").conCodigo(ReservaAcceso.ESTADO_INVALIDO);
        }
        cancelarYLiberar(reserva);
        return new ReservaCanceladaResponse(reserva.getId(), reserva.getCodigoReserva(), reserva.getEstado());
    }

    /**
     * Cada reserva se bloquea y se vuelve a revisar antes de cancelarla: entre la búsqueda y la cancelación pudo
     * confirmarse su pago o renovarse su plazo, y en ese caso no se toca.
     */
    @Override
    @Scheduled(fixedDelayString = "${app.reserva.expiracion-intervalo-ms:60000}")
    public int cancelarExpiradas() {
        int canceladas = 0;
        for (Long id : catalogoReservaRepository.idsReservasVencidas(ReservaAcceso.ABIERTAS, reservaAcceso.ahora())) {
            Reserva reserva = reservaRepository.findByIdForUpdate(id).orElse(null);
            if (reserva != null && reservaAcceso.estaExpirada(reserva)) {
                cancelarYLiberar(reserva);
                canceladas++;
            }
        }
        if (canceladas > 0) {
            log.info("Se cancelaron {} reservas por vencimiento del bloqueo", canceladas);
        }
        return canceladas;
    }

    /**
     * Los boletos se conservan como historial, pero sin asiento ni cobro de asiento, y el total se recalcula:
     * el asiento queda libre y el cupo también, porque la disponibilidad no cuenta reservas CANCELADA.
     */
    private void cancelarYLiberar(Reserva reserva) {
        reserva.setEstado(EstadoReserva.CANCELADA);
        List<Boleto> boletos = boletoRepository.findByReserva_IdOrderByOrdenTramoAscIdAsc(reserva.getId());
        boletos.forEach(AsientosReserva::liberar);
        calculadora.aplicar(reserva, calculadora.calcular(boletos, reserva.getPromocion(), false));
        reservaRepository.save(reserva);
    }
}
