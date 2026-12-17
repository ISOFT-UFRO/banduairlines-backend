package com.banduairlines.service.checkin;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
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
import com.banduairlines.security.UsuarioActual;

@Service
public class CheckinItinerarioService {

    private static final String RESERVA_NO_ENCONTRADA = "No hay reservas registradas bajo estos datos";

    private final ReservaRepository reservaRepository;
    private final BoletoRepository boletoRepository;
    private final SeguimientoVueloRepository seguimientoRepository;
    private final CheckinService checkinService;
    private final UsuarioActual usuarioActual;
    private final Clock clock;

    public CheckinItinerarioService(
            ReservaRepository reservaRepository,
            BoletoRepository boletoRepository,
            SeguimientoVueloRepository seguimientoRepository,
            CheckinService checkinService,
            UsuarioActual usuarioActual,
            Clock clock) {
        this.reservaRepository = reservaRepository;
        this.boletoRepository = boletoRepository;
        this.seguimientoRepository = seguimientoRepository;
        this.checkinService = checkinService;
        this.usuarioActual = usuarioActual;
        this.clock = clock;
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
                .map(vuelo -> mapearVuelo(vuelo, retrasosPorVuelo))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ItinerarioDTO> consultarItinerarioUsuarioActual() {
        Long usuarioId = usuarioActual.exigirId();
        List<Reserva> reservas = reservaRepository.findByUsuarioId(usuarioId);
        if (reservas.isEmpty()) {
            return List.of();
        }

        LocalDateTime ahora = LocalDateTime.now(clock);
        Map<Long, Vuelo> vuelosFuturos = new LinkedHashMap<>();

        for (Reserva reserva : reservas) {
            for (Boleto boleto : boletoRepository.findByReserva(reserva)) {
                Vuelo vuelo = boleto.getVueloId();
                if (vuelo.getSalidaProgramada().isAfter(ahora)) {
                    vuelosFuturos.putIfAbsent(vuelo.getId(), vuelo);
                }
            }
        }

        if (vuelosFuturos.isEmpty()) {
            return List.of();
        }

        Map<Long, Integer> retrasosPorVuelo = seguimientoRepository
                .findByVueloIdInOrderBySalidaProgramadaAsc(vuelosFuturos.keySet())
                .stream()
                .collect(Collectors.toMap(
                        SeguimientoVuelo::getVueloId,
                        SeguimientoVuelo::retrasoVigente));

        return vuelosFuturos.values().stream()
                .sorted(Comparator.comparing(Vuelo::getSalidaProgramada))
                .map(vuelo -> mapearVuelo(vuelo, retrasosPorVuelo))
                .toList();
    }

    private ItinerarioDTO mapearVuelo(Vuelo vuelo, Map<Long, Integer> retrasosPorVuelo) {
        return new ItinerarioDTO(
                vuelo.getCodigoVuelo(),
                vuelo.getSalidaProgramada(),
                vuelo.getLlegadaProgramada(),
                vuelo.getEstado(),
                retrasosPorVuelo.getOrDefault(vuelo.getId(), 0),
                new ItinerarioDTO.TramoDTO(
                        vuelo.getRuta().getOrigen().getCodigoIata(),
                        vuelo.getRuta().getDestino().getCodigoIata()));
    }
}
