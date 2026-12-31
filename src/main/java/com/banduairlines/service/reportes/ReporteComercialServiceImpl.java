package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteComercialRequest;
import com.banduairlines.dto.reportes.ReporteComercialResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.repository.ReporteComercialRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
public class ReporteComercialServiceImpl implements ReporteComercialService {

    private final ReporteComercialRepository repository;

    public ReporteComercialServiceImpl(ReporteComercialRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteComercialResponse obtener(FiltroReporteComercialRequest filtro) {
        if (filtro == null || filtro.desde() == null || filtro.hasta() == null
                || !filtro.isPeriodoValido()) {
            throw new ReglaNegocioException("La fecha desde no puede ser posterior a la fecha hasta");
        }

        var rango = RangoFechasReportes.normalizar(filtro.desde(), filtro.hasta());
        LocalDate desde = rango.desde();
        LocalDate hasta = rango.hasta();
        Long rutaId = filtro.rutaId();
        Long packTarifarioId = filtro.packTarifarioId();

        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();

        LocalDateTime inicioAnterior = rango.inicioAnterior().atStartOfDay();
        LocalDateTime finAnteriorExclusivo = inicio;

        LocalDate fechaMinimaDisponible = repository.obtenerFechaMinimaDisponible();

        var ventasActual = repository.obtenerKpisVentas(inicio, finExclusivo, rutaId, packTarifarioId);
        var ventasAnterior = repository.obtenerKpisVentas(inicioAnterior, finAnteriorExclusivo, rutaId, packTarifarioId);
        var ocupacionActualProj = repository.obtenerOcupacionComercial(inicio, finExclusivo, rutaId, packTarifarioId);
        var ocupacionAnteriorProj = repository.obtenerOcupacionComercial(inicioAnterior, finAnteriorExclusivo, rutaId, packTarifarioId);

        BigDecimal ingresosActual = ceroSiNull(ventasActual != null ? ventasActual.getIngresosTotalesClp() : null);
        BigDecimal ingresosAnterior = ceroSiNull(ventasAnterior != null ? ventasAnterior.getIngresosTotalesClp() : null);
        long boletosActual = valor(ventasActual != null ? ventasActual.getBoletosVendidos() : null);
        long boletosAnterior = valor(ventasAnterior != null ? ventasAnterior.getBoletosVendidos() : null);
        BigDecimal ingresosExtrasActual = ceroSiNull(ventasActual != null ? ventasActual.getIngresosExtrasClp() : null);
        BigDecimal ingresosExtrasAnterior = ceroSiNull(ventasAnterior != null ? ventasAnterior.getIngresosExtrasClp() : null);
        long boletosConExtras = valor(ventasActual != null ? ventasActual.getBoletosConExtras() : null);

        BigDecimal ticketActual = dividirRedondeado(ingresosActual, boletosActual, 0);
        BigDecimal ticketAnterior = dividirRedondeado(ingresosAnterior, boletosAnterior, 0);

        BigDecimal pctExtrasSobreVentas = porcentajeSobreMonto(ingresosExtrasActual, ingresosActual);

        BigDecimal ocupacionActual = ceroSiNull(ocupacionActualProj != null ? ocupacionActualProj.getOcupacionComercialPct() : null);
        BigDecimal ocupacionAnterior = ceroSiNull(ocupacionAnteriorProj != null ? ocupacionAnteriorProj.getOcupacionComercialPct() : null);
        long capacidadAnterior = valor(ocupacionAnteriorProj != null ? ocupacionAnteriorProj.getCapacidadTotal() : null);

        var kpis = new ReporteComercialResponse.Kpis(
                ingresosActual,
                variacionPct(ingresosActual, ingresosAnterior),
                boletosActual,
                variacionPct(BigDecimal.valueOf(boletosActual), BigDecimal.valueOf(boletosAnterior)),
                ticketActual,
                variacionPct(ticketActual, ticketAnterior),
                ingresosExtrasActual,
                variacionPct(ingresosExtrasActual, ingresosExtrasAnterior),
                pctExtrasSobreVentas,
                ocupacionActual,
                capacidadAnterior > 0L
                        ? ocupacionActual.subtract(ocupacionAnterior).setScale(1, RoundingMode.HALF_UP)
                        : null
        );

        var evolucion = repository.obtenerEvolucionDiaria(inicio, finExclusivo, rutaId, packTarifarioId).stream()
                .map(f -> new ReporteComercialResponse.EvolucionDiaria(
                        f.getFecha(),
                        ceroSiNull(f.getIngresosClp()),
                        valor(f.getBoletosVendidos())))
                .toList();

        var filasPacks = repository.obtenerVentasPorPackYCabina(inicio, finExclusivo, rutaId, packTarifarioId);
        long totalBoletosPacks = filasPacks.stream()
                .mapToLong(f -> valor(f.getCantidadBoletos()))
                .sum();
        var ventasPorPack = filasPacks.stream()
                .map(f -> new ReporteComercialResponse.VentaPackCabina(
                        f.getEtiqueta(),
                        valor(f.getCantidadBoletos()),
                        porcentaje(valor(f.getCantidadBoletos()), totalBoletosPacks),
                        ceroSiNull(f.getIngresosClp())))
                .toList();

        var rutasRentables = repository.obtenerRutasRentables(inicio, finExclusivo, rutaId, packTarifarioId).stream()
                .map(f -> new ReporteComercialResponse.RutaRentable(
                        f.getRutaId(),
                        f.getRutaIata(),
                        f.getOrigenDestino(),
                        valor(f.getBoletosVendidos()),
                        ceroSiNull(f.getOcupacionPct()),
                        ceroSiNull(f.getIngresoTarifasClp()),
                        ceroSiNull(f.getIngresoExtrasClp()),
                        ceroSiNull(f.getTotalRecaudadoClp())))
                .toList();

        var ingresosPorExtras = repository.obtenerIngresosPorExtras(inicio, finExclusivo, rutaId, packTarifarioId).stream()
                .map(f -> new ReporteComercialResponse.IngresoExtra(
                        f.getTipo(),
                        f.getNombre(),
                        ceroSiNull(f.getIngresosClp()),
                        valor(f.getCantidad())))
                .toList();

        var resumenExtras = new ReporteComercialResponse.ResumenComprasExtras(
                porcentaje(boletosConExtras, boletosActual),
                dividirRedondeado(ingresosExtrasActual, boletosActual, 0)
        );

        return new ReporteComercialResponse(
                desde,
                hasta,
                fechaMinimaDisponible,
                rutaId,
                packTarifarioId,
                kpis,
                evolucion,
                ventasPorPack,
                rutasRentables,
                ingresosPorExtras,
                resumenExtras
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

    private BigDecimal dividirRedondeado(BigDecimal monto, long divisor, int escala) {
        if (divisor <= 0L || monto == null) {
            return BigDecimal.ZERO.setScale(escala, RoundingMode.HALF_UP);
        }
        return monto.divide(BigDecimal.valueOf(divisor), escala, RoundingMode.HALF_UP);
    }

    private BigDecimal ceroSiNull(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private long valor(Long valor) {
        return valor != null ? valor : 0L;
    }
}
