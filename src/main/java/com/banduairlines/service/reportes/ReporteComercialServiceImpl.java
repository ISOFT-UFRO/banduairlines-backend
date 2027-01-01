package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteComercialRequest;
import com.banduairlines.dto.reportes.ReporteComercialResponse;
import com.banduairlines.repository.ReporteComercialRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.banduairlines.service.reportes.MetricasReportesHelper.ceroSiNull;
import static com.banduairlines.service.reportes.MetricasReportesHelper.diferenciaPuntosPct;
import static com.banduairlines.service.reportes.MetricasReportesHelper.dividirRedondeado;
import static com.banduairlines.service.reportes.MetricasReportesHelper.porcentaje;
import static com.banduairlines.service.reportes.MetricasReportesHelper.porcentajeSobreMonto;
import static com.banduairlines.service.reportes.MetricasReportesHelper.valor;
import static com.banduairlines.service.reportes.MetricasReportesHelper.variacionPct;

@Service
public class ReporteComercialServiceImpl implements ReporteComercialService {

    private final ReporteComercialRepository repository;

    public ReporteComercialServiceImpl(ReporteComercialRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteComercialResponse obtener(FiltroReporteComercialRequest filtro) {
        var rango = RangoFechasReportes.normalizar(
                filtro != null ? filtro.desde() : null,
                filtro != null ? filtro.hasta() : null);
        LocalDate desde = rango.desde();
        LocalDate hasta = rango.hasta();
        Long rutaId = filtro.rutaId();
        Long packTarifarioId = filtro.packTarifarioId();

        LocalDateTime inicio = rango.inicio();
        LocalDateTime finExclusivo = rango.finExclusivo();
        LocalDateTime inicioAnterior = rango.inicioAnteriorDt();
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
                variacionPct(boletosActual, boletosAnterior),
                ticketActual,
                variacionPct(ticketActual, ticketAnterior),
                ingresosExtrasActual,
                variacionPct(ingresosExtrasActual, ingresosExtrasAnterior),
                pctExtrasSobreVentas,
                ocupacionActual,
                diferenciaPuntosPct(ocupacionActual, ocupacionAnterior, capacidadAnterior > 0L)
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
}
