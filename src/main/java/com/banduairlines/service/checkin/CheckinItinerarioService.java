package com.banduairlines.service.checkin;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.banduairlines.dto.checkin.ItinerarioDTO;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.model.Boleto;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.Vuelo;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.ReservaRepository;
import com.banduairlines.security.UsuarioActual;
import com.banduairlines.service.tracking.EstadoOperacional;
import com.banduairlines.service.tracking.EstadoOperacionalConsulta;

@Service
public class CheckinItinerarioService {

    private static final String RESERVA_NO_ENCONTRADA = "No hay reservas registradas bajo estos datos";

    private final ReservaRepository reservaRepository;
    private final BoletoRepository boletoRepository;
    private final EstadoOperacionalConsulta estadosTracking;
    private final CheckinService checkinService;
    private final UsuarioActual usuarioActual;

    public CheckinItinerarioService(
            ReservaRepository reservaRepository,
            BoletoRepository boletoRepository,
            EstadoOperacionalConsulta estadosTracking,
            CheckinService checkinService,
            UsuarioActual usuarioActual) {
        this.reservaRepository = reservaRepository;
        this.boletoRepository = boletoRepository;
        this.estadosTracking = estadosTracking;
        this.checkinService = checkinService;
        this.usuarioActual = usuarioActual;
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

        return mapearVuelos(vuelosPorId.values());
    }

    // Incluye los vuelos que ya salieron, para poder mostrar "En vuelo" y "Aterrizado"
    @Transactional(readOnly = true)
    public List<ItinerarioDTO> consultarItinerarioUsuarioActual() {
        Long usuarioId = usuarioActual.exigirId();

        Map<Long, Vuelo> vuelosPorId = new LinkedHashMap<>();
        for (Reserva reserva : reservaRepository.findByUsuarioId(usuarioId)) {
            for (Boleto boleto : boletoRepository.findByReserva(reserva)) {
                Vuelo vuelo = boleto.getVueloId();
                vuelosPorId.putIfAbsent(vuelo.getId(), vuelo);
            }
        }

        return mapearVuelos(vuelosPorId.values().stream()
                .sorted(Comparator.comparing(Vuelo::getSalidaProgramada))
                .toList());
    }

    private List<ItinerarioDTO> mapearVuelos(Collection<Vuelo> vuelos) {
        Map<Long, EstadoOperacional> estados = estadosTracking.estadosDeVuelos(
                vuelos.stream().map(Vuelo::getId).toList());

        return vuelos.stream()
                .map(vuelo -> mapearVuelo(vuelo, estados.get(vuelo.getId())))
                .toList();
    }

    // Tracking no actualiza Vuelo.estado: solo se usa si el vuelo todavía no tiene seguimiento (seguimiento null)
    private ItinerarioDTO mapearVuelo(Vuelo vuelo, EstadoOperacional seguimiento) {
        return new ItinerarioDTO(
                vuelo.getCodigoVuelo(),
                vuelo.getSalidaProgramada(),
                vuelo.getLlegadaProgramada(),
                seguimiento != null ? seguimiento.estado() : vuelo.getEstado(),
                seguimiento != null ? seguimiento.retrasoMinutos() : 0,
                new ItinerarioDTO.TramoDTO(
                        vuelo.getRuta().getOrigen().getCodigoIata(),
                        vuelo.getRuta().getDestino().getCodigoIata()));
    }
}
