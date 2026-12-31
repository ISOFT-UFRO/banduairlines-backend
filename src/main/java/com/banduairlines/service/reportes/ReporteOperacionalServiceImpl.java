package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteOperacionalRequest;
import com.banduairlines.dto.reportes.ReporteOperacionalResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.enums.Estado;
import com.banduairlines.model.enums.EstadoVuelo;
import com.banduairlines.model.enums.OrigenEvento;
import com.banduairlines.repository.ReporteOperacionalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class ReporteOperacionalServiceImpl implements ReporteOperacionalService {

    private final ReporteOperacionalRepository repository;

    public ReporteOperacionalServiceImpl(ReporteOperacionalRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteOperacionalResponse obtener(FiltroReporteOperacionalRequest filtro) {
        if (filtro == null || filtro.desde() == null || filtro.hasta() == null
                || !filtro.isPeriodoValido()) {
            throw new ReglaNegocioException("La fecha desde no puede ser posterior a la fecha hasta");
        }

        var rango = RangoFechasReportes.normalizar(filtro.desde(), filtro.hasta());
        LocalDate desde = rango.desde();
        LocalDate hasta = rango.hasta();
        Long rutaId = filtro.rutaId();
        String claseCabina = filtro.claseCabina() != null ? filtro.claseCabina().name() : null;

        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();

        LocalDateTime inicioAnterior = rango.inicioAnterior().atStartOfDay();
        LocalDateTime finAnteriorExclusivo = inicio;

        LocalDate fechaMinimaDisponible = repository.obtenerFechaMinimaDisponible();

        var kpiActual = repository.obtenerKpis(inicio, finExclusivo, rutaId, claseCabina);
        var kpiAnterior = repository.obtenerKpis(inicioAnterior, finAnteriorExclusivo, rutaId, claseCabina);

        BigDecimal otpActual = ceroSiNull(kpiActual != null ? kpiActual.getPuntualidadOtpPct() : null);
        BigDecimal otpAnterior = ceroSiNull(kpiAnterior != null ? kpiAnterior.getPuntualidadOtpPct() : null);
        BigDecimal ocupacionActual = ceroSiNull(kpiActual != null ? kpiActual.getOcupacionPct() : null);
        BigDecimal ocupacionAnterior = ceroSiNull(kpiAnterior != null ? kpiAnterior.getOcupacionPct() : null);
        long vuelosActual = valor(kpiActual != null ? kpiActual.getVuelosOperados() : null);
        long vuelosAnterior = valor(kpiAnterior != null ? kpiAnterior.getVuelosOperados() : null);
        long pasajerosActual = valor(kpiActual != null ? kpiActual.getPasajerosTransportados() : null);
        long pasajerosAnterior = valor(kpiAnterior != null ? kpiAnterior.getPasajerosTransportados() : null);

        var flota = mapearFlota(repository.obtenerEstadoFlota());

        boolean tienePeriodoPrevio = vuelosAnterior > 0L;

        var kpis = new ReporteOperacionalResponse.Kpis(
                otpActual,
                tienePeriodoPrevio
                        ? otpActual.subtract(otpAnterior).setScale(1, RoundingMode.HALF_UP)
                        : null,
                ocupacionActual,
                tienePeriodoPrevio
                        ? ocupacionActual.subtract(ocupacionAnterior).setScale(1, RoundingMode.HALF_UP)
                        : null,
                vuelosActual,
                variacionPct(vuelosActual, vuelosAnterior),
                pasajerosActual,
                tienePeriodoPrevio ? variacionPct(pasajerosActual, pasajerosAnterior) : null,
                flota
        );

        var evolucion = repository.obtenerEvolucionDiaria(inicio, finExclusivo, rutaId, claseCabina).stream()
                .map(f -> new ReporteOperacionalResponse.EvolucionDiaria(
                        f.getFecha(),
                        ceroSiNull(f.getPuntualidadOtpPct()),
                        ceroSiNull(f.getRetrasoPromedioMin()),
                        valor(f.getVuelosOperados()),
                        valor(f.getPasajeros())))
                .toList();

        var desgloseEstados = mapearDesgloseEstados(
                repository.obtenerDesgloseEstados(inicio, finExclusivo, rutaId));

        var rutas = repository.obtenerRendimientoPorRuta(inicio, finExclusivo, rutaId, claseCabina).stream()
                .map(f -> new ReporteOperacionalResponse.RutaOperacional(
                        f.getRutaId(),
                        f.getRutaIata(),
                        f.getOrigenDestino(),
                        valor(f.getVuelos()),
                        ceroSiNull(f.getOcupacionPct()),
                        valor(f.getPasajeros()),
                        ceroSiNull(f.getPuntualidadOtpPct()),
                        ceroSiNull(f.getRetrasoPromedioMin())))
                .toList();

        var motivos = repository.obtenerMotivosRetraso(inicio, finExclusivo, rutaId).stream()
                .map(f -> new ReporteOperacionalResponse.MotivoRetraso(
                        f.getMotivo(),
                        valor(f.getMinutosAcumulados()),
                        valor(f.getCantidadEventos())))
                .toList();

        var resumenEventos = mapearEventos(
                repository.obtenerResumenEventosCambioEstado(inicio, finExclusivo, rutaId));

        return new ReporteOperacionalResponse(
                desde,
                hasta,
                fechaMinimaDisponible,
                rutaId,
                claseCabina,
                kpis,
                evolucion,
                desgloseEstados,
                rutas,
                motivos,
                resumenEventos
        );
    }

    private ReporteOperacionalResponse.EstadoFlota mapearFlota(
            List<ReporteOperacionalRepository.FlotaEstadoProjection> filas) {
        Map<Estado, Long> conteo = new EnumMap<>(Estado.class);
        for (Estado estado : Estado.values()) {
            conteo.put(estado, 0L);
        }
        filas.forEach(f -> {
            if (f.getEstado() != null) {
                try {
                    conteo.put(Estado.valueOf(f.getEstado()), valor(f.getCantidad()));
                } catch (IllegalArgumentException ignored) {
                }
            }
        });
        long activas = conteo.get(Estado.ACTIVA);
        long mantenimiento = conteo.get(Estado.MANTENIMIENTO);
        long retiradas = conteo.get(Estado.RETIRADA);
        return new ReporteOperacionalResponse.EstadoFlota(
                activas, mantenimiento, retiradas, activas + mantenimiento + retiradas);
    }

    private List<ReporteOperacionalResponse.EstadoVueloMetrica> mapearDesgloseEstados(
            List<ReporteOperacionalRepository.EstadoVueloProjection> filas) {
        Map<EstadoVuelo, Long> conteo = new EnumMap<>(EstadoVuelo.class);
        for (EstadoVuelo estado : EstadoVuelo.values()) {
            conteo.put(estado, 0L);
        }
        long total = 0L;
        for (var f : filas) {
            if (f.getEstado() != null) {
                try {
                    long cantidad = valor(f.getCantidad());
                    conteo.put(EstadoVuelo.valueOf(f.getEstado()), cantidad);
                    total += cantidad;
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        long totalFinal = total;
        return conteo.entrySet().stream()
                .sorted(Map.Entry.<EstadoVuelo, Long>comparingByValue(Comparator.reverseOrder()))
                .map(e -> new ReporteOperacionalResponse.EstadoVueloMetrica(
                        e.getKey().name(),
                        e.getValue(),
                        porcentaje(e.getValue(), totalFinal)))
                .toList();
    }

    private ReporteOperacionalResponse.ResumenEventosEstado mapearEventos(
            List<ReporteOperacionalRepository.EventoOrigenProjection> filas) {
        long manuales = 0L;
        long sistema = 0L;
        for (var f : filas) {
            if (OrigenEvento.MANUAL.name().equals(f.getOrigen())) {
                manuales = valor(f.getCantidad());
            } else if (OrigenEvento.SISTEMA.name().equals(f.getOrigen())) {
                sistema = valor(f.getCantidad());
            }
        }
        return new ReporteOperacionalResponse.ResumenEventosEstado(
                manuales, sistema, manuales + sistema);
    }

    private BigDecimal variacionPct(long actual, long anterior) {
        if (anterior <= 0L) {
            return null;
        }
        return BigDecimal.valueOf(actual - anterior)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(anterior), 1, RoundingMode.HALF_UP);
    }

    private BigDecimal porcentaje(long parte, long total) {
        if (total <= 0L) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(parte)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    private BigDecimal ceroSiNull(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
    }

    private long valor(Long valor) {
        return valor != null ? valor : 0L;
    }
}
