package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteFinancieroRequest;
import com.banduairlines.dto.reportes.ReporteFinancieroResponse;
import com.banduairlines.repository.ReporteFinancieroRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static com.banduairlines.service.reportes.MetricasReportesHelper.ceroSiNull;
import static com.banduairlines.service.reportes.MetricasReportesHelper.diferenciaPuntosPct;
import static com.banduairlines.service.reportes.MetricasReportesHelper.porcentaje;
import static com.banduairlines.service.reportes.MetricasReportesHelper.porcentajeSobreMonto;
import static com.banduairlines.service.reportes.MetricasReportesHelper.valor;
import static com.banduairlines.service.reportes.MetricasReportesHelper.variacionPct;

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
        var rango = RangoFechasReportes.normalizar(
                filtro != null ? filtro.desde() : null,
                filtro != null ? filtro.hasta() : null);
        LocalDate desde = rango.desde();
        LocalDate hasta = rango.hasta();
        String pasarela = filtro.pasarelaNormalizada();
        String estadoPago = filtro.estadoPago() != null ? filtro.estadoPago().name() : null;

        LocalDateTime inicio = rango.inicio();
        LocalDateTime finExclusivo = rango.finExclusivo();
        LocalDateTime inicioAnterior = rango.inicioAnteriorDt();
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
                variacionPct(pagosActual, pagosAnterior),
                tasaActual,
                diferenciaPuntosPct(tasaActual, tasaAnterior, pagosAnterior > 0L),
                reembolsosYCuponesActual,
                variacionPct(reembolsosYCuponesActual, reembolsosYCuponesAnterior),
                cuponesEmitidosCant,
                expActualCount,
                variacionPct(expActualCount, expAnteriorCount),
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
}
