package com.banduairlines.service.impl;

import com.banduairlines.dto.admin.AsientoRequest;
import com.banduairlines.dto.admin.AsientoResponse;
import com.banduairlines.exception.ConflictoException;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.model.Asiento;
import com.banduairlines.model.Avion;
import com.banduairlines.model.enums.ClaseCabina;
import com.banduairlines.repository.AsientoRepository;
import com.banduairlines.repository.AvionRepository;
import com.banduairlines.service.admin.AsientoService;
import com.banduairlines.service.tracking.RelojOperacional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AsientoServiceImpl implements AsientoService {

    private final AsientoRepository asientoRepository;
    private final AvionRepository avionRepository;
    private final RelojOperacional reloj;

    @Override
    @Transactional(readOnly = true)
    public List<AsientoResponse> obtenerAsientosPorAeronave(
            Long aeronaveId) {

        return asientoRepository.findByAeronaveId(aeronaveId)
                .stream()
                .map(this::convertirRespuesta)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AsientoResponse> obtenerAsientosPorClase(
            Long aeronaveId,
            ClaseCabina claseCabina) {

        return asientoRepository
                .findByAeronaveIdAndClaseCabina(aeronaveId, claseCabina)
                .stream()
                .map(this::convertirRespuesta)
                .toList();
    }

    @Override
    @Transactional
    public AsientoResponse crearAsiento(
            Long aeronaveId,
            Integer fila,
            String letra,
            ClaseCabina claseCabina,
            Boolean esPreferente) {

        Avion avion = avionRepository.findById(aeronaveId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Aeronave no encontrada: " + aeronaveId));

        Asiento asiento = Asiento.builder()
                .aeronave(avion)
                .fila(fila)
                .letra(letra.toUpperCase())
                .claseCabina(claseCabina)
                .esPreferente(esPreferente)
                .build();

        Asiento guardado = asientoRepository.save(asiento);
        return convertirRespuesta(guardado);
    }

    @Override
    @Transactional
    public AsientoResponse actualizar(Long id, AsientoRequest solicitud) {
        Asiento asiento = asientoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Asiento no encontrado con ID: " + id));

        Long aeronaveId = asiento.getAeronave().getId();
        String letra = solicitud.getLetra().toUpperCase();
        boolean cambiaClase = asiento.getClaseCabina() != solicitud.getClaseCabina();
        boolean cambiaCodigo = !asiento.getFila().equals(solicitud.getFila())
                || !asiento.getLetra().equals(letra);

        if ((cambiaClase || cambiaCodigo) && asientoRepository.contarBoletos(id) > 0) {
            throw new ConflictoException(
                    "El asiento tiene boletos asociados: solo se puede cambiar si es preferente")
                    .conCodigo("ASIENTO_EN_USO");
        }

        if (asientoRepository.existsByAeronaveIdAndFilaAndLetraAndIdNot(
                aeronaveId, solicitud.getFila(), letra, id)) {
            throw new ConflictoException(
                    "Ya existe el asiento " + solicitud.getFila() + letra + " en esta aeronave")
                    .conCodigo("ASIENTO_DUPLICADO");
        }

        if (cambiaClase) {
            exigirCupos(asiento);
        }

        asiento.setFila(solicitud.getFila());
        asiento.setLetra(letra);
        asiento.setClaseCabina(solicitud.getClaseCabina());
        asiento.setEsPreferente(solicitud.getEsPreferente());
        return convertirRespuesta(asientoRepository.save(asiento));
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        Asiento asiento = asientoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Asiento no encontrado con ID: " + id));

        if (asientoRepository.contarBoletos(id) > 0) {
            throw new ConflictoException(
                    "No se puede eliminar el asiento porque tiene boletos asociados")
                    .conCodigo("ASIENTO_EN_USO");
        }

        exigirCupos(asiento);
        asientoRepository.delete(asiento);
    }

    private void exigirCupos(Asiento asiento) {
        if (asientoRepository.contarVuelosSinCuposLibres(
                asiento.getAeronave().getId(), asiento.getClaseCabina(), reloj.ahora()) > 0) {
            throw new ConflictoException(
                    "Hay vuelos futuros que ya vendieron todos los asientos de esa clase")
                    .conCodigo("CUPOS_INSUFICIENTES");
        }
    }

    private AsientoResponse convertirRespuesta(Asiento asiento) {
        return new AsientoResponse(
                asiento.getId(),
                asiento.getAeronave().getId(),
                asiento.getFila(),
                asiento.getLetra(),
                asiento.getClaseCabina(),
                asiento.getEsPreferente());
    }
}