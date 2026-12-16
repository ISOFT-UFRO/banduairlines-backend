package com.banduairlines.service.impl;

import com.banduairlines.dto.admin.AeropuertoAdminRequest;
import com.banduairlines.dto.admin.AeropuertoAdminResponse;
import com.banduairlines.exception.ConflictoException;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.Aeropuerto;
import com.banduairlines.repository.AeropuertoAdminRepository;
import com.banduairlines.service.admin.AeropuertoAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AeropuertoAdminServiceImpl implements AeropuertoAdminService {

    private final AeropuertoAdminRepository aeropuertoRepository;

    @Transactional(readOnly = true)
    @Override
    public List<AeropuertoAdminResponse> listar() {
        return aeropuertoRepository.findAllByOrderByCiudadAscCodigoIataAsc()
                .stream()
                .map(this::convertirRespuesta)
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public AeropuertoAdminResponse obtenerPorId(Long id) {
        return convertirRespuesta(buscarAeropuerto(id));
    }

    @Transactional
    @Override
    public AeropuertoAdminResponse crear(AeropuertoAdminRequest solicitud) {
        exigirCodigoLibre(solicitud.codigoIata());

        Aeropuerto aeropuerto = new Aeropuerto();
        asignarDatos(aeropuerto, solicitud);
        return convertirRespuesta(aeropuertoRepository.save(aeropuerto));
    }

    @Transactional
    @Override
    public AeropuertoAdminResponse actualizar(Long id, AeropuertoAdminRequest solicitud) {
        Aeropuerto aeropuerto = buscarAeropuerto(id);

        boolean cambiaCodigo = !aeropuerto.getCodigoIata().equals(solicitud.codigoIata());
        if (cambiaCodigo && aeropuertoRepository.contarRutas(id) > 0) {
            throw new ConflictoException(
                    "No se puede cambiar el código IATA porque el aeropuerto tiene rutas asociadas")
                    .conCodigo("AEROPUERTO_EN_USO");
        }
        if (cambiaCodigo) {
            exigirCodigoLibre(solicitud.codigoIata());
        }

        asignarDatos(aeropuerto, solicitud);
        return convertirRespuesta(aeropuertoRepository.save(aeropuerto));
    }

    @Transactional
    @Override
    public void eliminar(Long id) {
        Aeropuerto aeropuerto = buscarAeropuerto(id);

        if (aeropuertoRepository.contarRutas(id) > 0) {
            throw new ConflictoException(
                    "No se puede eliminar el aeropuerto porque tiene rutas asociadas")
                    .conCodigo("AEROPUERTO_EN_USO");
        }

        aeropuertoRepository.delete(aeropuerto);
    }

    private Aeropuerto buscarAeropuerto(Long id) {
        return aeropuertoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Aeropuerto no encontrado con ID: " + id));
    }

    private void exigirCodigoLibre(String codigoIata) {
        if (aeropuertoRepository.existsByCodigoIata(codigoIata)) {
            throw new ConflictoException("Ya existe un aeropuerto con el código IATA: " + codigoIata)
                    .conCodigo("AEROPUERTO_DUPLICADO");
        }
    }

    // Sin zona horaria se conserva la que tiene; en uno nuevo es America/Santiago (valor del modelo).
    private void asignarDatos(Aeropuerto aeropuerto, AeropuertoAdminRequest solicitud) {
        String zonaHoraria = solicitud.zonaHoraria();
        if (zonaHoraria != null && !zonaHoraria.isBlank()) {
            if (!ZoneId.getAvailableZoneIds().contains(zonaHoraria)) {
                throw new ReglaNegocioException("La zona horaria no existe: " + zonaHoraria)
                        .conCodigo("ZONA_HORARIA_INVALIDA");
            }
            aeropuerto.setZonaHoraria(zonaHoraria);
        }

        aeropuerto.setCodigoIata(solicitud.codigoIata());
        aeropuerto.setNombre(solicitud.nombre());
        aeropuerto.setCiudad(solicitud.ciudad());
        aeropuerto.setPais(solicitud.pais());
    }

    private AeropuertoAdminResponse convertirRespuesta(Aeropuerto aeropuerto) {
        return new AeropuertoAdminResponse(
                aeropuerto.getId(),
                aeropuerto.getCodigoIata(),
                aeropuerto.getNombre(),
                aeropuerto.getCiudad(),
                aeropuerto.getPais(),
                aeropuerto.getZonaHoraria());
    }
}
