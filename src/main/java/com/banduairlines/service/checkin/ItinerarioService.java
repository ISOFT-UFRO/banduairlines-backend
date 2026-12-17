package com.banduairlines.service.checkin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.banduairlines.dto.checkin.ItinerarioDTO;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.model.Boleto;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.SeguimientoVuelo;
import com.banduairlines.model.Vuelo;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.ReservaRepository;
import com.banduairlines.repository.SeguimientoVueloRepository;

@Service
public class ItinerarioReservaService {

    private static final String RESERVA_NO_ENCONTRADA = "No hay reservas registradas bajo estos datos";

    private final ReservaRepository reservaRepository;
    private final BoletoRepository boletoRepository;
    private final SeguimientoVueloRepository seguimientoRepository;
    private final CheckinService checkinService;

    public ItinerarioReservaService(
            ReservaRepository reservaRepository,
            BoletoRepository boletoRepository,
            SeguimientoVueloRepository seguimientoRepository,
            CheckinService checkinService) {
        this.reservaRepository = reservaRepository;
        this.boletoRepository = boletoRepository;
        this.seguimientoRepository = seguimientoRepository;
        this.checkinService = checkinService;
    }

    @Transactional(readOnly = true)
    public List<ItinerarioDTO> consultarItinerario(String pnr, String apellidos) {
        Reserva reserva = reservaRepository.findByCodigoReserva(pnr)
                .orElseThrow(() -> new RecursoNoEncontradoException(RESERVA_NO_ENCONTRADA));
        if (!checkinService.verificarApellidos(reserva, apellidos)) {
            throw new RecursoNoEncontradoException(RESERVA_NO_ENCONTRADA);
        }

        Map<Long, Vuelo> vuelosPorId = new LinkedHashMap<>();
        for (Boleto boleto : boletoRepository.findByReserva_IdOrderByOrdenTramoAscIdAsc(reserva.getId())) {
            Vuelo vuelo = boleto.getVueloId();
            vuelosPorId.putIfAbsent(vuelo.getId(), vuelo);
        }

        if (vuelosPorId.isEmpty()) {
            return List.of();
        }

        Map<Long, Integer> retrasosPorVuelo = seguimientoRepository
                .findByVueloIdInOrderBySalidaProgramadaAsc(vuelosPorId.keySet())
                .stream()
                .collect(Collectors.toMap(
                        SeguimientoVuelo::getVueloId,
                        SeguimientoVuelo::retrasoVigente));

        return vuelosPorId.values().stream()
                .map(vuelo -> new ItinerarioDTO(
                        vuelo.getCodigoVuelo(),
                        vuelo.getSalidaProgramada(),
                        vuelo.getLlegadaProgramada(),
                        vuelo.getEstado(),
                        retrasosPorVuelo.getOrDefault(vuelo.getId(), 0),
                        new ItinerarioDTO.TramoDTO(
                                vuelo.getRuta().getOrigen().getCodigoIata(),
                                vuelo.getRuta().getDestino().getCodigoIata())))
                .toList();
    }
}
