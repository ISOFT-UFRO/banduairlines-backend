package com.banduairlines.service.reportes;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Funciones de cálculo y normalización nulas compartidas entre los servicios de reportes.
 */
final class MetricasReportesHelper {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private MetricasReportesHelper() {
    }

    static BigDecimal variacionPct(BigDecimal actual, BigDecimal anterior) {
        if (anterior == null || anterior.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return actual.subtract(anterior)
                .multiply(CIEN)
                .divide(anterior, 1, RoundingMode.HALF_UP);
    }

    static BigDecimal variacionPct(long actual, long anterior) {
        if (anterior <= 0L) {
            return null;
        }
        return BigDecimal.valueOf(actual - anterior)
                .multiply(CIEN)
                .divide(BigDecimal.valueOf(anterior), 1, RoundingMode.HALF_UP);
    }

    static BigDecimal diferenciaPuntosPct(BigDecimal actual, BigDecimal anterior, boolean tieneBaseAnterior) {
        if (!tieneBaseAnterior) {
            return null;
        }
        return ceroSiNull(actual).subtract(ceroSiNull(anterior)).setScale(1, RoundingMode.HALF_UP);
    }

    static BigDecimal porcentaje(long parte, long total) {
        if (total <= 0L) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(parte)
                .multiply(CIEN)
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    static BigDecimal porcentajeSobreMonto(BigDecimal parte, BigDecimal total) {
        if (total == null || total.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return ceroSiNull(parte).multiply(CIEN)
                .divide(total, 1, RoundingMode.HALF_UP);
    }

    static BigDecimal dividirRedondeado(BigDecimal monto, long divisor, int escala) {
        if (divisor <= 0L || monto == null) {
            return BigDecimal.ZERO.setScale(escala, RoundingMode.HALF_UP);
        }
        return monto.divide(BigDecimal.valueOf(divisor), escala, RoundingMode.HALF_UP);
    }

    static BigDecimal ceroSiNull(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    static BigDecimal ceroEscala1SiNull(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
    }

    static long valor(Long valor) {
        return valor != null ? valor : 0L;
    }
}
