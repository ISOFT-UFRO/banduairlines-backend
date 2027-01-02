package com.banduairlines.repository;

import com.banduairlines.model.Vuelo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface ReporteResumen3DiasRepository extends JpaRepository<Vuelo, Long> {

    interface KpisResumen3DiasProjection {
        BigDecimal getIngresosTotalesClp();
        BigDecimal getOcupacionPromedioPct();
        Long getCapacidadTotal();
        BigDecimal getPuntualidadOtpPct();
        Long getPasajerosTransportados();
        Long getVuelosOperados();
    }

    interface DiaResumenProjection {
        LocalDate getFecha();
        BigDecimal getIngresosClp();
        BigDecimal getIngresoTarifasClp();
        BigDecimal getIngresosExtrasClp();
        Long getPasajeros();
        BigDecimal getOcupacionPct();
        Long getVuelosTotales();
        Long getVuelosEnHora();
        Long getVuelosRetrasados();
        Long getVuelosProgramados();
        Long getVuelosEnCurso();
        BigDecimal getPuntualidadOtpPct();
        BigDecimal getRetrasoPromedioMin();
        Long getTransaccionesExitosas();
        String getObservacion();
    }

    @Query(value = """
            WITH boletos_ventas AS (
                SELECT b.id AS boleto_id, b.precio_tarifa
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                WHERE r.estado = 'CONFIRMADA'
                  AND r.created_at >= :inicio
                  AND r.created_at < :finExclusivo
            ),
            extras_ventas AS (
                SELECT be.boleto_id, COALESCE(SUM(be.cantidad * be.precio_unitario), 0) AS monto_extras
                FROM boleto_extras be
                JOIN boletos_ventas bv ON bv.boleto_id = be.boleto_id
                GROUP BY be.boleto_id
            ),
            ingresos_totales AS (
                SELECT COALESCE(SUM(bv.precio_tarifa), 0) + COALESCE(SUM(ev.monto_extras), 0) AS total_clp
                FROM boletos_ventas bv
                LEFT JOIN extras_ventas ev ON ev.boleto_id = bv.boleto_id
            ),
            vuelos_operados AS (
                SELECT
                    v.id,
                    (
                        COALESCE(sv.estado_actual, v.estado) = 'RETRASADO'
                        OR EXISTS (
                            SELECT 1 FROM evento_estado ee
                            WHERE ee.seguimiento_vuelo_id = sv.id
                              AND (ee.estado_nuevo = 'RETRASADO' OR COALESCE(ee.retraso_minutos, 0) > 0)
                        )
                    ) AS fue_retrasado
                FROM vuelos v
                LEFT JOIN seguimiento_vuelo sv ON sv.vuelo_id = v.id
                WHERE v.salida_programada >= :inicio
                  AND v.salida_programada < :finExclusivo
                  AND COALESCE(sv.estado_actual, v.estado) <> 'CANCELADO'
            ),
            capacidad AS (
                SELECT COALESCE(SUM(ccv.capacidad), 0) AS total_asientos
                FROM capacidades_cabina_vuelo ccv
                JOIN vuelos_operados vo ON vo.id = ccv.vuelo_id
            ),
            pasajeros AS (
                SELECT
                    COUNT(b.id) AS total_pasajeros,
                    COUNT(b.id) FILTER (WHERE p.tipo <> 'BEBE') AS asientos_ocupados
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN pasajeros p ON p.id = b.pasajero_id
                JOIN vuelos_operados vo ON vo.id = b.vuelo_id
                WHERE r.estado = 'CONFIRMADA'
            )
            SELECT
                (SELECT total_clp FROM ingresos_totales) AS ingresos_totales_clp,
                COALESCE(ROUND(
                    ((SELECT asientos_ocupados FROM pasajeros)::NUMERIC
                     / NULLIF((SELECT total_asientos FROM capacidad), 0)) * 100, 1
                ), 0) AS ocupacion_promedio_pct,
                (SELECT total_asientos FROM capacidad) AS capacidad_total,
                COALESCE(ROUND(
                    (COUNT(vo.id) FILTER (WHERE NOT vo.fue_retrasado)::NUMERIC
                     / NULLIF(COUNT(vo.id), 0)) * 100, 1
                ), 0) AS puntualidad_otp_pct,
                (SELECT total_pasajeros FROM pasajeros) AS pasajeros_transportados,
                COUNT(vo.id) AS vuelos_operados
            FROM vuelos_operados vo
            """, nativeQuery = true)
    KpisResumen3DiasProjection obtenerKpisPeriodo(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo);

    @Query(value = """
            WITH dias AS (
                SELECT CAST(gs AS DATE) AS fecha
                FROM generate_series(CAST(:desde AS DATE), CAST(:hasta AS DATE), INTERVAL '1 day') AS gs
            ),
            boletos_ventas AS (
                SELECT
                    b.id AS boleto_id,
                    CAST(r.created_at AS DATE) AS fecha,
                    b.precio_tarifa
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                WHERE r.estado = 'CONFIRMADA'
                  AND r.created_at >= :inicio
                  AND r.created_at < :finExclusivo
            ),
            extras_ventas AS (
                SELECT be.boleto_id, COALESCE(SUM(be.cantidad * be.precio_unitario), 0) AS monto_extras
                FROM boleto_extras be
                JOIN boletos_ventas bv ON bv.boleto_id = be.boleto_id
                GROUP BY be.boleto_id
            ),
            ventas_dia AS (
                SELECT
                    bv.fecha,
                    COALESCE(SUM(bv.precio_tarifa), 0) AS ingreso_tarifas_clp,
                    COALESCE(SUM(ev.monto_extras), 0) AS ingresos_extras_clp
                FROM boletos_ventas bv
                LEFT JOIN extras_ventas ev ON ev.boleto_id = bv.boleto_id
                GROUP BY bv.fecha
            ),
            pagos_dia AS (
                SELECT
                    CAST(COALESCE(p.fecha_pago, p.created_at) AS DATE) AS fecha,
                    COUNT(p.id) AS transacciones_exitosas
                FROM pagos p
                WHERE p.estado = 'PAGADO'
                  AND COALESCE(p.fecha_pago, p.created_at) >= :inicio
                  AND COALESCE(p.fecha_pago, p.created_at) < :finExclusivo
                GROUP BY CAST(COALESCE(p.fecha_pago, p.created_at) AS DATE)
            ),
            vuelos_operados AS (
                SELECT
                    v.id,
                    CAST(v.salida_programada AS DATE) AS fecha,
                    COALESCE(sv.estado_actual, v.estado) AS estado_efectivo,
                    sv.id AS seguimiento_id,
                    (
                        COALESCE(sv.estado_actual, v.estado) = 'RETRASADO'
                        OR EXISTS (
                            SELECT 1 FROM evento_estado ee
                            WHERE ee.seguimiento_vuelo_id = sv.id
                              AND (ee.estado_nuevo = 'RETRASADO' OR COALESCE(ee.retraso_minutos, 0) > 0)
                        )
                    ) AS fue_retrasado,
                    COALESCE((
                        SELECT ee.retraso_minutos
                        FROM evento_estado ee
                        WHERE ee.seguimiento_vuelo_id = sv.id
                          AND ee.retraso_minutos IS NOT NULL
                        ORDER BY ee.fecha_cambio DESC, ee.id DESC
                        LIMIT 1
                    ), 0) AS retraso_minutos
                FROM vuelos v
                LEFT JOIN seguimiento_vuelo sv ON sv.vuelo_id = v.id
                WHERE v.salida_programada >= :inicio
                  AND v.salida_programada < :finExclusivo
                  AND COALESCE(sv.estado_actual, v.estado) <> 'CANCELADO'
            ),
            vuelos_dia AS (
                SELECT
                    vo.fecha,
                    COUNT(vo.id) AS vuelos_totales,
                    COUNT(vo.id) FILTER (WHERE NOT vo.fue_retrasado) AS vuelos_en_hora,
                    COUNT(vo.id) FILTER (WHERE vo.fue_retrasado) AS vuelos_retrasados,
                    COUNT(vo.id) FILTER (WHERE vo.estado_efectivo = 'PROGRAMADO') AS vuelos_programados,
                    COUNT(vo.id) FILTER (WHERE vo.estado_efectivo IN ('EMBARCANDO', 'DESPEGADO', 'EN_VUELO')) AS vuelos_en_curso,
                    COALESCE(ROUND(
                        (COUNT(vo.id) FILTER (WHERE NOT vo.fue_retrasado)::NUMERIC
                         / NULLIF(COUNT(vo.id), 0)) * 100, 1
                    ), 0) AS puntualidad_otp_pct,
                    COALESCE(ROUND(AVG(vo.retraso_minutos)::NUMERIC, 1), 0) AS retraso_promedio_min
                FROM vuelos_operados vo
                GROUP BY vo.fecha
            ),
            capacidad_dia AS (
                SELECT
                    vo.fecha,
                    COALESCE(SUM(ccv.capacidad), 0) AS total_asientos
                FROM capacidades_cabina_vuelo ccv
                JOIN vuelos_operados vo ON vo.id = ccv.vuelo_id
                GROUP BY vo.fecha
            ),
            pasajeros_dia AS (
                SELECT
                    vo.fecha,
                    COUNT(b.id) AS total_pasajeros,
                    COUNT(b.id) FILTER (WHERE p.tipo <> 'BEBE') AS asientos_ocupados
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN pasajeros p ON p.id = b.pasajero_id
                JOIN vuelos_operados vo ON vo.id = b.vuelo_id
                WHERE r.estado = 'CONFIRMADA'
                GROUP BY vo.fecha
            ),
            observacion_dia AS (
                SELECT DISTINCT ON (vo.fecha)
                    vo.fecha,
                    TRIM(ee.motivo) AS observacion
                FROM vuelos_operados vo
                JOIN evento_estado ee ON ee.seguimiento_vuelo_id = vo.seguimiento_id
                WHERE NULLIF(TRIM(ee.motivo), '') IS NOT NULL
                GROUP BY vo.fecha, TRIM(ee.motivo)
                ORDER BY vo.fecha, COUNT(*) DESC, TRIM(ee.motivo) ASC
            )
            SELECT
                d.fecha AS fecha,
                COALESCE(vd.ingreso_tarifas_clp, 0) + COALESCE(vd.ingresos_extras_clp, 0) AS ingresos_clp,
                COALESCE(vd.ingreso_tarifas_clp, 0) AS ingreso_tarifas_clp,
                COALESCE(vd.ingresos_extras_clp, 0) AS ingresos_extras_clp,
                COALESCE(psd.total_pasajeros, 0) AS pasajeros,
                COALESCE(ROUND(
                    (COALESCE(psd.asientos_ocupados, 0)::NUMERIC
                     / NULLIF(COALESCE(cd.total_asientos, 0), 0)) * 100, 1
                ), 0) AS ocupacion_pct,
                COALESCE(vld.vuelos_totales, 0) AS vuelos_totales,
                COALESCE(vld.vuelos_en_hora, 0) AS vuelos_en_hora,
                COALESCE(vld.vuelos_retrasados, 0) AS vuelos_retrasados,
                COALESCE(vld.vuelos_programados, 0) AS vuelos_programados,
                COALESCE(vld.vuelos_en_curso, 0) AS vuelos_en_curso,
                COALESCE(vld.puntualidad_otp_pct, 0) AS puntualidad_otp_pct,
                COALESCE(vld.retraso_promedio_min, 0) AS retraso_promedio_min,
                COALESCE(pgd.transacciones_exitosas, 0) AS transacciones_exitosas,
                od.observacion AS observacion
            FROM dias d
            LEFT JOIN ventas_dia vd ON vd.fecha = d.fecha
            LEFT JOIN pagos_dia pgd ON pgd.fecha = d.fecha
            LEFT JOIN vuelos_dia vld ON vld.fecha = d.fecha
            LEFT JOIN capacidad_dia cd ON cd.fecha = d.fecha
            LEFT JOIN pasajeros_dia psd ON psd.fecha = d.fecha
            LEFT JOIN observacion_dia od ON od.fecha = d.fecha
            ORDER BY d.fecha ASC
            """, nativeQuery = true)
    List<DiaResumenProjection> obtenerResumenPorDia(
            @Param("desde") LocalDate desde,
            @Param("hasta") LocalDate hasta,
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo);

    @Query(value = """
            SELECT LEAST(
                (SELECT MIN(CAST(v.salida_programada AS DATE)) FROM vuelos v),
                (SELECT MIN(CAST(r.created_at AS DATE)) FROM reservas r),
                (SELECT MIN(CAST(COALESCE(p.fecha_pago, p.created_at) AS DATE)) FROM pagos p)
            )
            """, nativeQuery = true)
    java.time.LocalDate obtenerFechaMinimaDisponible();
}
