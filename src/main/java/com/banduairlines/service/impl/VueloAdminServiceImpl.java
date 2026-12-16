package com.banduairlines.service.impl;

import com.banduairlines.dto.busqueda.ProgramacionVueloResponse;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.model.SeguimientoVuelo;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.enums.EstadoVuelo;
import com.banduairlines.repository.SeguimientoVueloRepository;
import com.banduairlines.repository.VueloAdminRepository;
import com.banduairlines.service.admin.VueloAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VueloAdminServiceImpl implements VueloAdminService {

    private final VueloAdminRepository vueloRepository;
    private final SeguimientoVueloRepository seguimientoRepository;

    @Transactional(readOnly = true)
    @Override
    public List<ProgramacionVueloResponse> listar() {
        return convertir(vueloRepository.findAllByOrderBySalidaProgramadaDesc());
    }

    @Transactional(readOnly = true)
    @Override
    public ProgramacionVueloResponse obtenerPorId(Long id) {
        Vuelo vuelo = vueloRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Vuelo no encontrado con ID: " + id));

        return convertir(List.of(vuelo)).getFirst();
    }

    // El estado real lo lleva Tracking; Vuelo.estado solo se usa si el vuelo aún no tiene seguimiento.
    private List<ProgramacionVueloResponse> convertir(List<Vuelo> vuelos) {
        List<Long> ids = vuelos.stream().map(Vuelo::getId).toList();
        Map<Long, EstadoVuelo> estados = seguimientoRepository.findByVueloIdInOrderBySalidaProgramadaAsc(ids)
                .stream()
                .collect(Collectors.toMap(SeguimientoVuelo::getVueloId, SeguimientoVuelo::getEstadoActual));

        return vuelos.stream()
                .map(vuelo -> convertirRespuesta(vuelo, estados.getOrDefault(vuelo.getId(), vuelo.getEstado())))
                .toList();
    }

    private ProgramacionVueloResponse convertirRespuesta(Vuelo vuelo, EstadoVuelo estado) {
        return ProgramacionVueloResponse.builder()
                .id(vuelo.getId())
                .codigoVuelo(vuelo.getCodigoVuelo())
                .rutaId(vuelo.getRuta().getId())
                .origenCodigoIata(vuelo.getRuta().getOrigen().getCodigoIata())
                .destinoCodigoIata(vuelo.getRuta().getDestino().getCodigoIata())
                .aeronaveId(vuelo.getAeronave().getId())
                .aeronaveMatricula(vuelo.getAeronave().getMatricula())
                .aeronaveModelo(vuelo.getAeronave().getModelo())
                .salidaProgramada(vuelo.getSalidaProgramada())
                .llegadaProgramada(vuelo.getLlegadaProgramada())
                .duracionMinutos(Duration.between(
                        vuelo.getSalidaProgramada(), vuelo.getLlegadaProgramada()).toMinutes())
                .estado(estado.name())
                .createdAt(vuelo.getCreatedAt())
                .build();
    }
}
