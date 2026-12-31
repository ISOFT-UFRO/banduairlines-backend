package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteFinancieroRequest;
import com.banduairlines.dto.reportes.ReporteFinancieroResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.repository.ReporteFinancieroRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
public class ReporteFinancieroServiceImpl implements ReporteFinancieroService {

    private static final DateTimeFormatter FORMATO_FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final ReporteFinancieroRepository repository;

    public ReporteFinancieroServiceImpl(ReporteFinancieroRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteFinancieroResponse obtener(FiltroReporteFinancieroRequest filtro) {
        if (filtro == null || filtro.desde() == null || filtro.hasta() == null
                || !filtro.isPeriodoValido()) {
            throw new ReglaNegocioException("La fecha desde no puede ser posterior a la fecha hasta");
        }

        var rango = RangoFechasReportes.normalizar(filtro.desde(), filtro.hasta());
        LocalDate desde = rango.desde();
        LocalDate hasta = rango.hasta();
        String pasarela = filtro.pasarelaNormalizada();
        String estadoPago = filtro.estadoPago() != null ? filtro.estadoPago().name() : null;

        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();

        LocalDateTime inicioAnterior = rango.inicioAnterior().atStartOfDay();
        LocalDateTime finAnteriorExclusivo = inicio;

        LocalDate fechaMinimaDisponible = repository.obtenerFechaMinimaDisponible();

        var kpiActual = repository.obtenerKpisPagos(inicio, finExclusivo, pasarela, estadoPago);
        var kpiAnterior = repository.obtenerKpisPagos(inicioAnterior, finAnteriorExclusivo, pasarela, estadoPago);

        var expiradasActual = repository.obtenerReservasExpiradas(inicio, finExclusivo);
        var expiradasAnterior = repository.obtenerReservasExpiradas(inicioAnterior, finAnteriorExclusivo);

        var cuponesActual = repository.obtenerResumenCupones(inicio, finExclusivo, pasarela);
        var cuponesAnterior = repository.obtenerResumenCupones(inicioAnterior, finAnteriorExclusivo, pasarela);
        BigDecimal reembolsosFlowActual = ceroSiNull(repository.obtenerMontoReembolsosFlow(inicio, finExclusivo, pasarela));
        BigDecimal reembolsosFlowAnterior = ceroSiNull(repository.obtenerMontoReembolsosFlow(inicioAnterior, finAnteriorExclusivo, pasarela));

        BigDecimal recaudacionActual = ceroSiNull(kpiActual != null ? kpiActual.getRecaudacionConfirmadaClp() : null);
        BigDecimal recaudacionAnterior = ceroSiNull(kpiAnterior != null ? kpiAnterior.getRecaudacionConfirmadaClp() : null);
        long pagosActual = valor(kpiActual != null ? kpiActual.getPagosProcesados() : null);
        long pagosAnterior = valor(kpiAnterior != null ? kpiAnterior.getPagosProcesados() : null);
        BigDecimal tasaActual = ceroSiNull(kpiActual != null ? kpiActual.getTasaExitoPagoPct() : null);
        BigDecimal tasaAnterior = ceroSiNull(kpiAnterior != null ? kpiAnterior.getTasaExitoPagoPct() : null);

        long cuponesEmitidosCant = valor(cuponesActual != null ? cuponesActual.getCuponesEmitidosCantidad() : null);
        BigDecimal cuponesEmitidosClp = ceroSiNull(cuponesActual != null ? cuponesActual.getCuponesEmitidosClp() : null);
        long cuponesUtilizadosCant = valor(cuponesActual != null ? cuponesActual.getCuponesUtilizadosCantidad() : null);
        BigDecimal cuponesUtilizadosClp = ceroSiNull(cuponesActual != null ? cuponesActual.getCuponesUtilizadosClp() : null);

        BigDecimal reembolsosYCuponesActual = cuponesEmitidosClp.add(reembolsosFlowActual);
        BigDecimal cuponesEmitidosAntClp = ceroSiNull(cuponesAnterior != null ? cuponesAnterior.getCuponesEmitidosClp() : null);
        BigDecimal reembolsosYCuponesAnterior = cuponesEmitidosAntClp.add(reembolsosFlowAnterior);

        long expActualCount = valor(expiradasActual != null ? expiradasActual.getReservasExpiradas() : null);
        long expAnteriorCount = valor(expiradasAnterior != null ? expiradasAnterior.getReservasExpiradas() : null);
        BigDecimal montoExpiradoActual = ceroSiNull(expiradasActual != null ? expiradasActual.getMontoExpiradoClp() : null);

        var kpis = new ReporteFinancieroResponse.Kpis(
                recaudacionActual,
                variacionPct(recaudacionActual, recaudacionAnterior),
                pagosActual,
                variacionPct(BigDecimal.valueOf(pagosActual), BigDecimal.valueOf(pagosAnterior)),
                tasaActual,
                pagosAnterior > 0L
                        ? tasaActual.subtract(tasaAnterior).setScale(1, RoundingMode.HALF_UP)
                        : null,
                reembolsosYCuponesActual,
                variacionPct(reembolsosYCuponesActual, reembolsosYCuponesAnterior),
                cuponesEmitidosCant,
                expActualCount,
                variacionPct(BigDecimal.valueOf(expActualCount), BigDecimal.valueOf(expAnteriorCount)),
                montoExpiradoActual
        );

        var evolucion = repository.obtenerEvolucionDiaria(inicio, finExclusivo, pasarela, estadoPago).stream()
                .map(f -> new ReporteFinancieroResponse.EvolucionDiaria(
                        f.getFecha(),
                        ceroSiNull(f.getConfirmadosClp()),
                        ceroSiNull(f.getPendientesExpiradosClp()),
                        ceroSiNull(f.getRechazadosClp()),
                        valor(f.getTransaccionesConfirmadas()),
                        valor(f.getTransaccionesTotales()),
                        valor(f.getReservasExpiradas())))
                .toList();

        var filasMedios = repository.obtenerParticipacionMediosPago(inicio, finExclusivo, pasarela, estadoPago);
        BigDecimal totalMedios = filasMedios.stream()
                .map(f -> ceroSiNull(f.getMontoClp()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        var participacion = filasMedios.stream()
                .map(f -> new ReporteFinancieroResponse.ParticipacionMedioPago(
                        f.getMedioPago(),
                        ceroSiNull(f.getMontoClp()),
                        porcentajeSobreMonto(ceroSiNull(f.getMontoClp()), totalMedios),
                        valor(f.getCantidad())))
                .toList();

        var conciliacion = repository.obtenerConciliacionTransacciones(inicio, finExclusivo, pasarela, estadoPago).stream()
                .map(f -> new ReporteFinancieroResponse.ConciliacionTransaccion(
                        "#" + (f.getFlowOrder() != null ? f.getFlowOrder() : f.getPagoId()),
                        f.getCodigoReserva(),
                        f.getFechaHora() != null ? f.getFechaHora().format(FORMATO_FECHA_HORA) : "",
                        f.getMedioPago(),
                        ceroSiNull(f.getMontoClp()),
                        f.getEstado(),
                        f.getResultado()))
                .toList();

        BigDecimal pctCanjeados = porcentaje(cuponesUtilizadosCant, cuponesEmitidosCant);
        BigDecimal pctVigentes = cuponesEmitidosCant > 0L
                ? BigDecimal.valueOf(100).subtract(pctCanjeados).setScale(1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        var filasMotivos = repository.obtenerMotivosReembolso(inicio, finExclusivo, pasarela);
        long totalMotivos = filasMotivos.stream().mapToLong(f -> valor(f.getCantidad())).sum();
        var motivos = filasMotivos.stream()
                .map(f -> new ReporteFinancieroResponse.MotivoReembolso(
                        f.getMotivo(),
                        porcentaje(valor(f.getCantidad()), totalMotivos),
                        valor(f.getCantidad())))
                .toList();

        var gestionDevoluciones = new ReporteFinancieroResponse.GestionDevoluciones(
                cuponesEmitidosCant,
                cuponesEmitidosClp,
                cuponesUtilizadosCant,
                cuponesUtilizadosClp,
                pctCanjeados,
                pctVigentes,
                motivos
        );

        return new ReporteFinancieroResponse(
                desde,
                hasta,
                fechaMinimaDisponible,
                pasarela,
                estadoPago,
                repository.listarPasarelasDisponibles(),
                kpis,
                evolucion,
                participacion,
                conciliacion,
                gestionDevoluciones
        );
    }

    private BigDecimal variacionPct(BigDecimal actual, BigDecimal anterior) {
        if (anterior == null || anterior.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return actual.subtract(anterior)
                .multiply(BigDecimal.valueOf(100))
                .divide(anterior, 1, RoundingMode.HALF_UP);
    }

    private BigDecimal porcentajeSobreMonto(BigDecimal parte, BigDecimal total) {
        if (total == null || total.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return parte.multiply(BigDecimal.valueOf(100))
                .divide(total, 1, RoundingMode.HALF_UP);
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
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private long valor(Long valor) {
        return valor != null ? valor : 0L;
    }
}
