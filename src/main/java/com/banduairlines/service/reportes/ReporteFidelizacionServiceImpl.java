package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteFidelizacionRequest;
import com.banduairlines.dto.reportes.ReporteFidelizacionResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.enums.Nivel;
import com.banduairlines.model.enums.TipoMovimiento;
import com.banduairlines.repository.ReporteFidelizacionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class ReporteFidelizacionServiceImpl implements ReporteFidelizacionService {

    private final ReporteFidelizacionRepository repository;

    public ReporteFidelizacionServiceImpl(ReporteFidelizacionRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteFidelizacionResponse obtener(FiltroReporteFidelizacionRequest filtro) {
        if (filtro == null || filtro.desde() == null || filtro.hasta() == null
                || !filtro.isPeriodoValido()) {
            throw new ReglaNegocioException("La fecha desde no puede ser posterior a la fecha hasta");
        }

        var rango = RangoFechasReportes.normalizar(filtro.desde(), filtro.hasta());
        LocalDate desde = rango.desde();
        LocalDate hasta = rango.hasta();
        String nivelSocio = filtro.nivelSocio() != null ? filtro.nivelSocio().name() : null;
        Long promocionId = filtro.promocionId();

        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime finExclusivo = hasta.plusDays(1).atStartOfDay();

        LocalDateTime inicioAnterior = rango.inicioAnterior().atStartOfDay();
        LocalDateTime finAnteriorExclusivo = inicio;

        LocalDate fechaMinimaDisponible = repository.obtenerFechaMinimaDisponible();

        var sociosAct = repository.obtenerKpisSocios(inicio, finExclusivo, nivelSocio);
        var sociosAnt = repository.obtenerKpisSocios(inicioAnterior, finAnteriorExclusivo, nivelSocio);
        var millasAct = repository.obtenerKpisMillas(inicio, finExclusivo, nivelSocio, promocionId);
        var millasAnt = repository.obtenerKpisMillas(inicioAnterior, finAnteriorExclusivo, nivelSocio, promocionId);
        var promosAct = repository.obtenerKpisPromociones(inicio, finExclusivo, nivelSocio, promocionId);
        var promosAnt = repository.obtenerKpisPromociones(inicioAnterior, finAnteriorExclusivo, nivelSocio, promocionId);

        long nuevosActual = valor(sociosAct != null ? sociosAct.getNuevosSocios() : null);
        long nuevosAnterior = valor(sociosAnt != null ? sociosAnt.getNuevosSocios() : null);
        long activosActual = valor(sociosAct != null ? sociosAct.getSociosActivosTotales() : null);
        long activosAnterior = valor(sociosAnt != null ? sociosAnt.getSociosActivosTotales() : null);

        long acumActual = valor(millasAct != null ? millasAct.getMillasAcumuladas() : null);
        long acumAnterior = valor(millasAnt != null ? millasAnt.getMillasAcumuladas() : null);
        long canjeActual = valor(millasAct != null ? millasAct.getMillasCanjeadas() : null);
        long canjeAnterior = valor(millasAnt != null ? millasAnt.getMillasCanjeadas() : null);
        long vuelosConMillas = valor(millasAct != null ? millasAct.getVuelosPagadosConMillas() : null);

        long cuponesActual = valor(promosAct != null ? promosAct.getCuponesPromocionalesUsados() : null);
        long cuponesAnterior = valor(promosAnt != null ? promosAnt.getCuponesPromocionalesUsados() : null);
        BigDecimal totalDescuento = ceroSiNull(promosAct != null ? promosAct.getTotalDescuentoClp() : null);

        var kpis = new ReporteFidelizacionResponse.Kpis(
                nuevosActual,
                variacionPct(nuevosActual, nuevosAnterior),
                activosActual,
                variacionPct(activosActual, activosAnterior),
                acumActual,
                variacionPct(acumActual, acumAnterior),
                canjeActual,
                variacionPct(canjeActual, canjeAnterior),
                cuponesActual,
                variacionPct(cuponesActual, cuponesAnterior),
                totalDescuento
        );

        var evolucion = repository.obtenerEvolucionDiaria(inicio, finExclusivo, nivelSocio, promocionId).stream()
                .map(f -> new ReporteFidelizacionResponse.EvolucionDiaria(
                        f.getFecha(),
                        valor(f.getMillasAcumuladas()),
                        valor(f.getMillasCanjeadas()),
                        valor(f.getNuevosSocios()),
                        valor(f.getUsosCupones())))
                .toList();

        var sociosPorNivel = mapearSociosPorNivel(
                repository.obtenerSociosPorNivel(finExclusivo, nivelSocio));

        var efectividad = repository.obtenerEfectividadPromociones(inicio, finExclusivo, nivelSocio, promocionId).stream()
                .map(f -> new ReporteFidelizacionResponse.EfectividadPromocion(
                        f.getCodigo(),
                        f.getTipoDescuento(),
                        ceroSiNull(f.getValor()),
                        valor(f.getUsosActuales()),
                        f.getUsosMaximos(),
                        ceroSiNull(f.getTotalDescontadoClp()),
                        ceroSiNull(f.getIngresoGeneradoClp())))
                .toList();

        var movimientosPorTipo = mapearMovimientosPorTipo(
                repository.obtenerMovimientosMillasPorTipo(inicio, finExclusivo, nivelSocio, promocionId));

        var boletosSocio = repository.obtenerBoletosConSocio(inicio, finExclusivo, nivelSocio, promocionId);
        long conSocio = valor(boletosSocio != null ? boletosSocio.getBoletosConSocio() : null);
        long totalBoletos = valor(boletosSocio != null ? boletosSocio.getTotalBoletos() : null);
        var beneficios = new ReporteFidelizacionResponse.BeneficiosPrograma(
                vuelosConMillas,
                porcentaje(conSocio, totalBoletos)
        );

        return new ReporteFidelizacionResponse(
                desde,
                hasta,
                fechaMinimaDisponible,
                nivelSocio,
                promocionId,
                kpis,
                evolucion,
                sociosPorNivel,
                efectividad,
                movimientosPorTipo,
                beneficios
        );
    }

    private List<ReporteFidelizacionResponse.SocioPorNivel> mapearSociosPorNivel(
            List<ReporteFidelizacionRepository.SocioNivelProjection> filas) {
        Map<Nivel, Long> conteo = new EnumMap<>(Nivel.class);
        for (Nivel n : Nivel.values()) {
            conteo.put(n, 0L);
        }
        long total = 0L;
        for (var f : filas) {
            if (f.getNivel() != null) {
                try {
                    long cant = valor(f.getCantidadSocios());
                    conteo.put(Nivel.valueOf(f.getNivel()), cant);
                    total += cant;
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        List<ReporteFidelizacionResponse.SocioPorNivel> salida = new ArrayList<>();
        for (Nivel n : List.of(Nivel.BASICO, Nivel.PLATA, Nivel.ORO)) {
            long cant = conteo.getOrDefault(n, 0L);
            salida.add(new ReporteFidelizacionResponse.SocioPorNivel(
                    n.name(), cant, porcentaje(cant, total)));
        }
        long platino = conteo.getOrDefault(Nivel.PLATINO, 0L);
        if (platino > 0L) {
            salida.add(new ReporteFidelizacionResponse.SocioPorNivel(
                    Nivel.PLATINO.name(), platino, porcentaje(platino, total)));
        }
        return salida;
    }

    private List<ReporteFidelizacionResponse.MovimientoMillasTipo> mapearMovimientosPorTipo(
            List<ReporteFidelizacionRepository.MovimientoTipoProjection> filas) {
        Map<TipoMovimiento, Long> conteo = new EnumMap<>(TipoMovimiento.class);
        for (TipoMovimiento t : TipoMovimiento.values()) {
            conteo.put(t, 0L);
        }
        for (var f : filas) {
            if (f.getTipo() != null) {
                try {
                    conteo.put(TipoMovimiento.valueOf(f.getTipo()), valor(f.getMillas()));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return List.of(
                new ReporteFidelizacionResponse.MovimientoMillasTipo(
                        TipoMovimiento.ACUMULACION.name(), "Acumulación por Vuelo",
                        conteo.get(TipoMovimiento.ACUMULACION)),
                new ReporteFidelizacionResponse.MovimientoMillasTipo(
                        TipoMovimiento.CANJE.name(), "Canje de Boletos",
                        conteo.get(TipoMovimiento.CANJE)),
                new ReporteFidelizacionResponse.MovimientoMillasTipo(
                        TipoMovimiento.AJUSTE.name(), "Ajustes del Programa",
                        conteo.get(TipoMovimiento.AJUSTE)),
                new ReporteFidelizacionResponse.MovimientoMillasTipo(
                        TipoMovimiento.EXPIRACION.name(), "Expiración de Millas",
                        conteo.get(TipoMovimiento.EXPIRACION))
        );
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
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private long valor(Long valor) {
        return valor != null ? valor : 0L;
    }
}
