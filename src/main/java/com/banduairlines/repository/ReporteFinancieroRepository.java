package com.banduairlines.repository;

import com.banduairlines.model.Pago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface ReporteFinancieroRepository extends JpaRepository<Pago, Long> {

    interface KpiPagosProjection {
        BigDecimal getRecaudacionConfirmadaClp();
        Long getPagosProcesados();
        BigDecimal getTasaExitoPagoPct();
    }

    interface ReservasExpiradasProjection {
        Long getReservasExpiradas();
        BigDecimal getMontoExpiradoClp();
    }

    interface CuponesResumenProjection {
        Long getCuponesEmitidosCantidad();
        BigDecimal getCuponesEmitidosClp();
        Long getCuponesUtilizadosCantidad();
        BigDecimal getCuponesUtilizadosClp();
    }

    interface MotivoReembolsoProjection {
        String getMotivo();
        Long getCantidad();
    }

    interface EvolucionDiariaFinancieraProjection {
        LocalDate getFecha();
        BigDecimal getConfirmadosClp();
        BigDecimal getPendientesExpiradosClp();
        BigDecimal getRechazadosClp();
        Long getTransaccionesConfirmadas();
        Long getTransaccionesTotales();
        Long getReservasExpiradas();
    }

    interface ParticipacionMedioPagoProjection {
        String getMedioPago();
        BigDecimal getMontoClp();
        Long getCantidad();
    }

    interface ConciliacionTransaccionProjection {
        Long getPagoId();
        Long getFlowOrder();
        String getCodigoReserva();
        LocalDateTime getFechaHora();
        String getMedioPago();
        BigDecimal getMontoClp();
        String getEstado();
        String getResultado();
    }

    @Query(value = """
            SELECT 'FLOW'
            WHERE EXISTS (SELECT 1 FROM pagos)
            """, nativeQuery = true)
    List<String> listarPasarelasDisponibles();

    @Query(value = """
            SELECT
                COALESCE(SUM(p.monto) FILTER (WHERE p.estado = 'PAGADO'), 0) AS recaudacion_confirmada_clp,
                COUNT(p.id) AS pagos_procesados,
                COALESCE(ROUND(
                    (COUNT(p.id) FILTER (WHERE p.estado = 'PAGADO')::NUMERIC / NULLIF(COUNT(p.id), 0)) * 100, 1
                ), 0) AS tasa_exito_pago_pct
            FROM pagos p
            WHERE COALESCE(p.fecha_pago, p.created_at) >= :inicio
              AND COALESCE(p.fecha_pago, p.created_at) < :finExclusivo
              AND (CAST(:pasarela AS VARCHAR) IS NULL OR UPPER(CAST(:pasarela AS VARCHAR)) = 'FLOW')
              AND (CAST(:estadoPago AS VARCHAR) IS NULL OR p.estado = CAST(:estadoPago AS VARCHAR))
            """, nativeQuery = true)
    KpiPagosProjection obtenerKpisPagos(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("pasarela") String pasarela,
            @Param("estadoPago") String estadoPago);

    @Query(value = """
            SELECT
                COUNT(r.id) AS reservas_expiradas,
                COALESCE(SUM(r.total), 0) AS monto_expirado_clp
            FROM reservas r
            WHERE r.estado = 'PENDIENTE_PAGO'
              AND (r.expira_en IS NULL OR r.expira_en < CURRENT_TIMESTAMP)
              AND r.created_at >= :inicio
              AND r.created_at < :finExclusivo
            """, nativeQuery = true)
    ReservasExpiradasProjection obtenerReservasExpiradas(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo);

    @Query(value = """
            WITH valor_por_cupon AS (
                SELECT
                    cr.id,
                    pr.usos_actuales,
                    COALESCE((
                        SELECT SUM(b.precio_tarifa)
                        FROM boletos b
                        WHERE b.reserva_id = cr.reserva_id AND b.pasajero_id = cr.pasajero_id
                    ), 0) + COALESCE((
                        SELECT SUM(be.cantidad * be.precio_unitario)
                        FROM boleto_extras be
                        JOIN boletos b ON b.id = be.boleto_id
                        WHERE b.reserva_id = cr.reserva_id AND b.pasajero_id = cr.pasajero_id
                    ), 0) AS valor_clp
                FROM cupones_reembolso cr
                JOIN promociones pr ON pr.id = cr.promocion_id
                WHERE cr.emitido_en >= :inicio
                  AND cr.emitido_en < :finExclusivo
                  AND (CAST(:pasarela AS VARCHAR) IS NULL OR UPPER(CAST(:pasarela AS VARCHAR)) = 'FLOW')
            )
            SELECT
                COUNT(id) AS cupones_emitidos_cantidad,
                COALESCE(SUM(valor_clp), 0) AS cupones_emitidos_clp,
                COUNT(id) FILTER (WHERE usos_actuales > 0) AS cupones_utilizados_cantidad,
                COALESCE(SUM(valor_clp) FILTER (WHERE usos_actuales > 0), 0) AS cupones_utilizados_clp
            FROM valor_por_cupon
            """, nativeQuery = true)
    CuponesResumenProjection obtenerResumenCupones(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("pasarela") String pasarela);

    @Query(value = """
            SELECT COALESCE(SUM(
                CASE
                    WHEN COALESCE(CAST(p.detalle_respuesta AS jsonb) -> 'reembolso' ->> 'monto', '') ~ '^[0-9]+(\\.[0-9]+)?$'
                        THEN (CAST(p.detalle_respuesta AS jsonb) -> 'reembolso' ->> 'monto')::NUMERIC
                    ELSE p.monto
                END
            ), 0)
            FROM pagos p
            WHERE p.detalle_respuesta IS NOT NULL
              AND (CAST(p.detalle_respuesta AS jsonb) -> 'reembolso') IS NOT NULL
              AND COALESCE(p.fecha_pago, p.created_at) >= :inicio
              AND COALESCE(p.fecha_pago, p.created_at) < :finExclusivo
              AND (CAST(:pasarela AS VARCHAR) IS NULL OR UPPER(CAST(:pasarela AS VARCHAR)) = 'FLOW')
            """, nativeQuery = true)
    BigDecimal obtenerMontoReembolsosFlow(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("pasarela") String pasarela);

    @Query(value = """
            SELECT
                TRIM(CAST(p.detalle_respuesta AS jsonb) -> 'reembolso' ->> 'motivo') AS motivo,
                COUNT(*) AS cantidad
            FROM pagos p
            WHERE p.detalle_respuesta IS NOT NULL
              AND (CAST(p.detalle_respuesta AS jsonb) -> 'reembolso') IS NOT NULL
              AND NULLIF(TRIM(CAST(p.detalle_respuesta AS jsonb) -> 'reembolso' ->> 'motivo'), '') IS NOT NULL
              AND COALESCE(p.fecha_pago, p.created_at) >= :inicio
              AND COALESCE(p.fecha_pago, p.created_at) < :finExclusivo
              AND (CAST(:pasarela AS VARCHAR) IS NULL OR UPPER(CAST(:pasarela AS VARCHAR)) = 'FLOW')
            GROUP BY TRIM(CAST(p.detalle_respuesta AS jsonb) -> 'reembolso' ->> 'motivo')
            ORDER BY cantidad DESC
            LIMIT 5
            """, nativeQuery = true)
    List<MotivoReembolsoProjection> obtenerMotivosReembolso(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("pasarela") String pasarela);

    @Query(value = """
            WITH pagos_dia AS (
                SELECT
                    CAST(COALESCE(p.fecha_pago, p.created_at) AS DATE) AS fecha,
                    COALESCE(SUM(p.monto) FILTER (WHERE p.estado = 'PAGADO'), 0) AS confirmados_clp,
                    COALESCE(SUM(p.monto) FILTER (WHERE p.estado = 'PENDIENTE'), 0) AS pendientes_clp,
                    COALESCE(SUM(p.monto) FILTER (WHERE p.estado = 'RECHAZADO'), 0) AS rechazados_clp,
                    COUNT(p.id) FILTER (WHERE p.estado = 'PAGADO') AS transacciones_confirmadas,
                    COUNT(p.id) AS transacciones_totales
                FROM pagos p
                WHERE COALESCE(p.fecha_pago, p.created_at) >= :inicio
                  AND COALESCE(p.fecha_pago, p.created_at) < :finExclusivo
                  AND (CAST(:pasarela AS VARCHAR) IS NULL OR UPPER(CAST(:pasarela AS VARCHAR)) = 'FLOW')
                  AND (CAST(:estadoPago AS VARCHAR) IS NULL OR p.estado = CAST(:estadoPago AS VARCHAR))
                GROUP BY CAST(COALESCE(p.fecha_pago, p.created_at) AS DATE)
            ),
            expiradas_dia AS (
                SELECT
                    CAST(r.created_at AS DATE) AS fecha,
                    COUNT(r.id) AS reservas_expiradas,
                    COALESCE(SUM(r.total), 0) AS monto_expirado_clp
                FROM reservas r
                WHERE r.estado = 'PENDIENTE_PAGO'
                  AND (r.expira_en IS NULL OR r.expira_en < CURRENT_TIMESTAMP)
                  AND r.created_at >= :inicio
                  AND r.created_at < :finExclusivo
                GROUP BY CAST(r.created_at AS DATE)
            )
            SELECT
                COALESCE(pd.fecha, ed.fecha) AS fecha,
                COALESCE(pd.confirmados_clp, 0) AS confirmados_clp,
                COALESCE(pd.pendientes_clp, ed.monto_expirado_clp, 0) AS pendientes_expirados_clp,
                COALESCE(pd.rechazados_clp, 0) AS rechazados_clp,
                COALESCE(pd.transacciones_confirmadas, 0) AS transacciones_confirmadas,
                COALESCE(pd.transacciones_totales, 0) AS transacciones_totales,
                COALESCE(ed.reservas_expiradas, 0) AS reservas_expiradas
            FROM pagos_dia pd
            FULL OUTER JOIN expiradas_dia ed ON ed.fecha = pd.fecha
            ORDER BY fecha ASC
            """, nativeQuery = true)
    List<EvolucionDiariaFinancieraProjection> obtenerEvolucionDiaria(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("pasarela") String pasarela,
            @Param("estadoPago") String estadoPago);

    @Query(value = """
            SELECT
                COALESCE(NULLIF(TRIM(p.medio_pago), ''), 'Sin especificar') AS medio_pago,
                COALESCE(SUM(p.monto), 0) AS monto_clp,
                COUNT(p.id) AS cantidad
            FROM pagos p
            WHERE COALESCE(p.fecha_pago, p.created_at) >= :inicio
              AND COALESCE(p.fecha_pago, p.created_at) < :finExclusivo
              AND (CAST(:pasarela AS VARCHAR) IS NULL OR UPPER(CAST(:pasarela AS VARCHAR)) = 'FLOW')
              AND p.estado = COALESCE(CAST(:estadoPago AS VARCHAR), 'PAGADO')
            GROUP BY COALESCE(NULLIF(TRIM(p.medio_pago), ''), 'Sin especificar')
            ORDER BY monto_clp DESC, cantidad DESC
            """, nativeQuery = true)
    List<ParticipacionMedioPagoProjection> obtenerParticipacionMediosPago(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("pasarela") String pasarela,
            @Param("estadoPago") String estadoPago);

    @Query(value = """
            SELECT
                p.id AS pago_id,
                p.flow_order AS flow_order,
                r.codigo_reserva AS codigo_reserva,
                COALESCE(p.fecha_pago, p.created_at) AS fecha_hora,
                COALESCE(NULLIF(TRIM(p.medio_pago), ''), 'Sin especificar') AS medio_pago,
                p.monto AS monto_clp,
                p.estado AS estado,
                CASE
                    WHEN p.estado = 'PAGADO' THEN 'Aprobado (Flow)'
                    WHEN p.estado = 'PENDIENTE' THEN 'Pendiente de pago'
                    ELSE COALESCE(
                        NULLIF(TRIM(CAST(p.detalle_respuesta AS jsonb) ->> 'motivoRechazo'), ''),
                        NULLIF(TRIM(CAST(p.detalle_respuesta AS jsonb) ->> 'motivo'), ''),
                        'Rechazado (Flow)'
                    )
                END AS resultado
            FROM pagos p
            JOIN reservas r ON r.id = p.reserva_id
            WHERE COALESCE(p.fecha_pago, p.created_at) >= :inicio
              AND COALESCE(p.fecha_pago, p.created_at) < :finExclusivo
              AND (CAST(:pasarela AS VARCHAR) IS NULL OR UPPER(CAST(:pasarela AS VARCHAR)) = 'FLOW')
              AND (CAST(:estadoPago AS VARCHAR) IS NULL OR p.estado = CAST(:estadoPago AS VARCHAR))
            ORDER BY COALESCE(p.fecha_pago, p.created_at) DESC, p.id DESC
            LIMIT 10
            """, nativeQuery = true)
    List<ConciliacionTransaccionProjection> obtenerConciliacionTransacciones(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("pasarela") String pasarela,
            @Param("estadoPago") String estadoPago);

    @Query(value = """
            SELECT LEAST(
                (SELECT MIN(CAST(COALESCE(p.fecha_pago, p.created_at) AS DATE)) FROM pagos p),
                (SELECT MIN(CAST(r.created_at AS DATE)) FROM reservas r),
                (SELECT MIN(CAST(cr.emitido_en AS DATE)) FROM cupones_reembolso cr)
            )
            """, nativeQuery = true)
    java.time.LocalDate obtenerFechaMinimaDisponible();
}
