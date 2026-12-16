package com.banduairlines.service.impl;

import com.banduairlines.dto.admin.ActualizarAvionRequest;
import com.banduairlines.dto.admin.AvionRequest;
import com.banduairlines.dto.admin.AvionResponse;
import com.banduairlines.exception.ConflictoException;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.model.Asiento;
import com.banduairlines.model.Avion;
import com.banduairlines.model.enums.Estado;
import com.banduairlines.repository.AsientoRepository;
import com.banduairlines.repository.AvionRepository;
import com.banduairlines.service.admin.AvionService;
import com.banduairlines.service.tracking.RelojOperacional;

import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AvionServiceImpl implements AvionService {

    private final AvionRepository avionRepository;
    private final AsientoRepository asientoRepository;
    private final RelojOperacional reloj;

    @Transactional
    @Override
    public AvionResponse crearAvion(AvionRequest request) {
        if (avionRepository.existsByMatricula(request.getMatricula())) {
            throw new ConflictoException("Ya existe una aeronave registrada con la matrícula: " + request.getMatricula());
        }

        Avion avion = Avion.builder()
                .matricula(request.getMatricula())
                .modelo(request.getModelo())
                .estado(Estado.ACTIVA)
                .build();

        Avion avionGuardado = avionRepository.save(avion);

        int totalAsientos = 0;
        if (request.getAsientos() != null && !request.getAsientos().isEmpty()) {
            List<Asiento> asientos = request.getAsientos().stream().map(aDto ->
                    Asiento.builder()
                            .aeronave(avionGuardado)
                            .fila(aDto.getFila())
                            .letra(aDto.getLetra().toUpperCase())
                            .claseCabina(aDto.getClaseCabina())
                            .esPreferente(aDto.getEsPreferente())
                            .build()
            ).collect(Collectors.toList());

            asientoRepository.saveAll(asientos);
            totalAsientos = asientos.size();
        }

        return AvionResponse.builder()
                .id(avionGuardado.getId())
                .matricula(avionGuardado.getMatricula())
                .modelo(avionGuardado.getModelo())
                .estado(avionGuardado.getEstado())
                .totalAsientos(totalAsientos)
                .build();
    }

    @Transactional(readOnly = true)
    @Override
    public AvionResponse obtenerPorId(Long id) {
        Avion avion = avionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Aeronave no encontrada con ID: " + id));

        int totalAsientos = asientoRepository.findByAeronaveId(id).size();

        return AvionResponse.builder()
                .id(avion.getId())
                .matricula(avion.getMatricula())
                .modelo(avion.getModelo())
                .estado(avion.getEstado())
                .totalAsientos(totalAsientos)
                .build();
    }

    @Transactional(readOnly = true)
    @Override
    public List<AvionResponse> listar() {
        return avionRepository.findAllByOrderByMatriculaAsc()
                .stream()
                .map(avion -> AvionResponse.builder()
                        .id(avion.getId())
                        .matricula(avion.getMatricula())
                        .modelo(avion.getModelo())
                        .estado(avion.getEstado())
                        .totalAsientos((int) avionRepository.contarAsientos(avion.getId()))
                        .build())
                .toList();
    }

    @Transactional
    @Override
    public AvionResponse actualizar(Long id, ActualizarAvionRequest solicitud) {
        Avion avion = avionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Aeronave no encontrada con ID: " + id));

        if (avionRepository.existsByMatriculaAndIdNot(solicitud.matricula(), id)) {
            throw new ConflictoException("Ya existe una aeronave registrada con la matrícula: " + solicitud.matricula());
        }

        avion.setMatricula(solicitud.matricula());
        avion.setModelo(solicitud.modelo());
        Avion avionGuardado = avionRepository.save(avion);

        return AvionResponse.builder()
                .id(avionGuardado.getId())
                .matricula(avionGuardado.getMatricula())
                .modelo(avionGuardado.getModelo())
                .estado(avionGuardado.getEstado())
                .totalAsientos((int) avionRepository.contarAsientos(id))
                .build();
    }

    @Transactional
    @Override
    public AvionResponse cambiarEstado(Long id, boolean activo) {
        Avion avion = avionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Aeronave no encontrada con ID: " + id));

        if (!activo && avionRepository.contarVuelosPendientes(id, reloj.ahora()) > 0) {
            throw new ConflictoException("No se puede desactivar la aeronave porque tiene vuelos pendientes")
                    .conCodigo("AERONAVE_CON_VUELOS_PENDIENTES");
        }

        avion.setEstado(activo ? Estado.ACTIVA : Estado.MANTENIMIENTO);
        Avion avionGuardado = avionRepository.save(avion);

        return AvionResponse.builder()
                .id(avionGuardado.getId())
                .matricula(avionGuardado.getMatricula())
                .modelo(avionGuardado.getModelo())
                .estado(avionGuardado.getEstado())
                .totalAsientos((int) avionRepository.contarAsientos(id))
                .build();
    }

    @Transactional
    @Override
    public void eliminar(Long id) {
        Avion avion = avionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Aeronave no encontrada con ID: " + id));

        if (avionRepository.contarVuelos(id) > 0 || avionRepository.contarBoletos(id) > 0) {
            throw new ConflictoException("No se puede eliminar la aeronave porque tiene vuelos o boletos asociados")
                    .conCodigo("AERONAVE_EN_USO");
        }

        asientoRepository.deleteAll(asientoRepository.findByAeronaveId(id));
        avionRepository.delete(avion);
    }
}