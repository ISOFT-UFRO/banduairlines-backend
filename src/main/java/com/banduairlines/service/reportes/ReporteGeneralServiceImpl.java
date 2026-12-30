package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.ReporteGeneralResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.enums.Estado;
import com.banduairlines.repository.ReporteGeneralRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class ReporteGeneralServiceImpl implements ReporteGeneralService {

    private final ReporteGeneralRepository repository;

    public ReporteGeneralServiceImpl(ReporteGeneralRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteGeneralResponse obtener(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null || hasta.isBefore(desde)
                || hasta.isEqual(LocalDate.MAX) || ChronoUnit.DAYS.between(desde, hasta) >= 366) {
            throw new ReglaNegocioException("El período debe estar ordenado y contener como máximo 366 días");
        }

        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();

        var ventas = repository.obtenerKpisVentas(inicio, finExclusivo);
        var operacion = repository.obtenerKpisOperacion(inicio, finExclusivo);

        var kpis = new ReporteGeneralResponse.Kpis(
                ceroSiNull(ventas != null ? ventas.getIngresosTotales() : null),
                ventas != null && ventas.getBoletosVendidos() != null ? ventas.getBoletosVendidos() : 0L,
                ceroSiNull(ventas != null ? ventas.getIngresosExtras() : null),
                ceroSiNull(operacion != null ? operacion.getLoadFactorPct() : null),
                ceroSiNull(operacion != null ? operacion.getPuntualidadOtpPct() : null)
        );

        var evolucion = repository.obtenerEvolucionDiaria(inicio, finExclusivo).stream()
                .map(f -> new ReporteGeneralResponse.EvolucionDiaria(
                        f.getFecha(),
                        ceroSiNull(f.getIngresosClp()),
                        f.getBoletosVendidos() != null ? f.getBoletosVendidos() : 0L))
                .toList();

        var packs = repository.obtenerIngresosPorPack(inicio, finExclusivo).stream()
                .map(f -> new ReporteGeneralResponse.IngresoPorPack(
                        f.getPack(),
                        f.getClaseCabina(),
                        f.getBoletos() != null ? f.getBoletos() : 0L,
                        ceroSiNull(f.getIngresosClp())))
                .toList();

        var topRutas = repository.obtenerTopRutas(inicio, finExclusivo).stream()
                .map(f -> new ReporteGeneralResponse.TopRuta(
                        f.getRutaIata(),
                        f.getOrigenDestino(),
                        f.getVuelosOperados() != null ? f.getVuelosOperados() : 0L,
                        f.getPasajeros() != null ? f.getPasajeros() : 0L,
                        ceroSiNull(f.getOcupacionPct()),
                        ceroSiNull(f.getPuntualidadPct()),
                        ceroSiNull(f.getIngresosTotales())))
                .toList();

        var extras = repository.obtenerIngresosExtras(inicio, finExclusivo).stream()
                .map(f -> new ReporteGeneralResponse.ExtraMetrica(
                        f.getTipo(),
                        f.getUnidades() != null ? f.getUnidades() : 0L,
                        ceroSiNull(f.getIngresosClp())))
                .toList();

        Map<String, Long> flota = new LinkedHashMap<>();
        for (Estado estado : Estado.values()) {
            flota.put(estado.name(), 0L);
        }
        repository.obtenerEstadoFlota().forEach(f ->
                flota.put(f.getEstado(), f.getCantidad() != null ? f.getCantidad() : 0L));

        return new ReporteGeneralResponse(kpis, evolucion, packs, topRutas, extras, flota);
    }

    private BigDecimal ceroSiNull(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
