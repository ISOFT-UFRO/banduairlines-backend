package com.banduairlines.service.impl;

import com.banduairlines.dto.busqueda.CapacidadCabinaItemDTO;
import com.banduairlines.dto.busqueda.ConfiguracionCabinasResponse;
import com.banduairlines.dto.busqueda.ConfigurarCabinasRequest;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.CapacidadCabinaVuelo;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.enums.ClaseCabina;
import com.banduairlines.repository.AsientoRepository;
import com.banduairlines.repository.CapacidadCabinaVueloRepository;
import com.banduairlines.repository.DisponibilidadBusquedaRepository;
import com.banduairlines.repository.VueloRepository;
import com.banduairlines.service.ConfiguracionCabinaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ConfiguracionCabinaServiceImpl implements ConfiguracionCabinaService {

    // --- Dependencias ---

    private final VueloRepository vueloRepository;
    private final CapacidadCabinaVueloRepository capacidadCabinaVueloRepository;
    private final AsientoRepository asientoRepository;
    private final DisponibilidadBusquedaRepository disponibilidadRepository;
    private final Clock clock;

    // --- Métodos ---

    @Override
    @Transactional
    public ConfiguracionCabinasResponse configurarCabinas(Long vueloId, ConfigurarCabinasRequest request) {

        Vuelo vuelo = vueloRepository.findById(vueloId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Vuelo no encontrado con ID: " + vueloId));

        Map<ClaseCabina, Integer> capacidades = normalizar(request.getCabinas());
        validarCapacidades(vuelo, capacidades);

        capacidadCabinaVueloRepository.eliminarPorVuelo(vuelo.getId());
        List<CapacidadCabinaVuelo> guardadas = capacidadCabinaVueloRepository.saveAll(
                capacidades.entrySet().stream()
                        .map(entry -> CapacidadCabinaVuelo.builder()
                                .vuelo(vuelo)
                                .claseCabina(entry.getKey())
                                .capacidad(entry.getValue())
                                .build())
                        .toList());

        return ConfiguracionCabinasResponse.builder()
                .vueloId(vuelo.getId())
                .mensaje("Configuración de cabinas actualizada exitosamente")
                .cabinas(guardadas.stream()
                        .sorted(Comparator.comparing(CapacidadCabinaVuelo::getClaseCabina))
                        .map(c -> CapacidadCabinaItemDTO.builder()
                                .claseCabina(c.getClaseCabina().name())
                                .capacidad(c.getCapacidad())
                                .build())
                        .toList())
                .build();
    }

    private Map<ClaseCabina, Integer> normalizar(List<CapacidadCabinaItemDTO> cabinas) {
        Map<ClaseCabina, Integer> capacidades = new EnumMap<>(ClaseCabina.class);
        for (CapacidadCabinaItemDTO item : cabinas) {
            ClaseCabina clase = convertirClase(item.getClaseCabina());
            if (capacidades.putIfAbsent(clase, item.getCapacidad()) != null) {
                throw new ReglaNegocioException("La clase de cabina " + clase.name() + " viene repetida")
                        .conCodigo("CLASE_CABINA_DUPLICADA");
            }
        }
        if (capacidades.values().stream().noneMatch(capacidad -> capacidad > 0)) {
            throw new ReglaNegocioException("Debe habilitar al menos una clase de cabina con capacidad mayor a 0")
                    .conCodigo("SIN_CABINAS_HABILITADAS");
        }
        return capacidades;
    }

    private ClaseCabina convertirClase(String valor) {
        try {
            return ClaseCabina.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException("Clase de cabina no válida: " + valor)
                    .conCodigo("CLASE_CABINA_INVALIDA");
        }
    }

    private void validarCapacidades(Vuelo vuelo, Map<ClaseCabina, Integer> capacidades) {
        int asientosAeronave = asientoRepository.findByAeronaveId(vuelo.getAeronave().getId()).size();
        int total = capacidades.values().stream().mapToInt(Integer::intValue).sum();
        if (asientosAeronave > 0 && total > asientosAeronave) {
            throw new ReglaNegocioException("La capacidad asignada (" + total + ") supera los "
                    + asientosAeronave + " asientos de la aeronave")
                    .conCodigo("CAPACIDAD_SUPERA_AERONAVE");
        }

        LocalDateTime ahora = LocalDateTime.now(clock);
        for (ClaseCabina clase : ClaseCabina.values()) {
            int capacidad = capacidades.getOrDefault(clase, 0);
            long ocupadas = disponibilidadRepository.contarPlazasOcupadas(vuelo.getId(), clase, ahora);
            if (capacidad < ocupadas) {
                throw new ReglaNegocioException("La capacidad de " + clase.name() + " no puede ser menor a las "
                        + ocupadas + " plazas ya ocupadas")
                        .conCodigo("CAPACIDAD_MENOR_A_OCUPADAS");
            }
        }
    }
}
