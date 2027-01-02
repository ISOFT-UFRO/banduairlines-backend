package com.banduairlines.repository;

import com.banduairlines.model.CuentaFidelizacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface ReporteFidelizacionRepository extends JpaRepository<CuentaFidelizacion, Long> {

    interface KpiSociosProjection {
        Long getNuevosSocios();
        Long getSociosActivosTotales();
    }

    interface KpiMillasProjection {
        Long getMillasAcumuladas();
        Long getMillasCanjeadas();
        Long getVuelosPagadosConMillas();
    }

    interface KpiPromocionesProjection {
        Long getCuponesPromocionalesUsados();
        BigDecimal getTotalDescuentoClp();
    }

    interface EvolucionDiariaFidelizacionProjection {
        LocalDate getFecha();
        Long getMillasAcumuladas();
        Long getMillasCanjeadas();
        Long getNuevosSocios();
        Long getUsosCupones();
    }

    interface SocioNivelProjection {
        String getNivel();
        Long getCantidadSocios();
    }

    interface EfectividadPromocionProjection {
        String getCodigo();
        String getTipoDescuento();
        BigDecimal getValor();
        Long getUsosActuales();
        Integer getUsosMaximos();
        BigDecimal getTotalDescontadoClp();
        BigDecimal getIngresoGeneradoClp();
    }

    interface MovimientoTipoProjection {
        String getTipo();
        Long getMillas();
    }

    interface BoletosSocioProjection {
        Long getBoletosConSocio();
        Long getTotalBoletos();
    }

    @Query(value = """
            SELECT
                COUNT(cf.usuario_id) FILTER (
                    WHERE cf.created_at >= :inicio AND cf.created_at < :finExclusivo
                ) AS nuevos_socios,
                COUNT(cf.usuario_id) FILTER (
                    WHERE u.activo = TRUE AND cf.created_at < :finExclusivo
                ) AS socios_activos_totales
            FROM cuentas_fidelizacion cf
            JOIN usuarios u ON u.id = cf.usuario_id
            WHERE (CAST(:nivelSocio AS VARCHAR) IS NULL OR cf.nivel = CAST(:nivelSocio AS VARCHAR))
            """, nativeQuery = true)
    KpiSociosProjection obtenerKpisSocios(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("nivelSocio") String nivelSocio);

    @Query(value = """
            SELECT
                COALESCE(SUM(ABS(mm.millas)) FILTER (WHERE mm.tipo = 'ACUMULACION'), 0) AS millas_acumuladas,
                COALESCE(SUM(ABS(mm.millas)) FILTER (WHERE mm.tipo = 'CANJE'), 0) AS millas_canjeadas,
                COUNT(mm.id) FILTER (WHERE mm.tipo = 'CANJE') AS vuelos_pagados_con_millas
            FROM movimientos_millas mm
            JOIN cuentas_fidelizacion cf ON cf.usuario_id = mm.usuario_id
            LEFT JOIN reservas r ON r.id = mm.reserva_id
            WHERE mm.created_at >= :inicio
              AND mm.created_at < :finExclusivo
              AND (CAST(:nivelSocio AS VARCHAR) IS NULL OR cf.nivel = CAST(:nivelSocio AS VARCHAR))
              AND (CAST(:promocionId AS BIGINT) IS NULL OR r.promocion_id = CAST(:promocionId AS BIGINT))
            """, nativeQuery = true)
    KpiMillasProjection obtenerKpisMillas(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("nivelSocio") String nivelSocio,
            @Param("promocionId") Long promocionId);

    @Query(value = """
            SELECT
                COUNT(r.id) AS cupones_promocionales_usados,
                COALESCE(SUM(r.descuento), 0) AS total_descuento_clp
            FROM reservas r
            LEFT JOIN cuentas_fidelizacion cf ON cf.usuario_id = r.usuario_id
            WHERE r.estado = 'CONFIRMADA'
              AND r.promocion_id IS NOT NULL
              AND NOT EXISTS (SELECT 1 FROM cupones_reembolso cr WHERE cr.promocion_id = r.promocion_id)
              AND r.created_at >= :inicio
              AND r.created_at < :finExclusivo
              AND (CAST(:nivelSocio AS VARCHAR) IS NULL OR cf.nivel = CAST(:nivelSocio AS VARCHAR))
              AND (CAST(:promocionId AS BIGINT) IS NULL OR r.promocion_id = CAST(:promocionId AS BIGINT))
            """, nativeQuery = true)
    KpiPromocionesProjection obtenerKpisPromociones(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("nivelSocio") String nivelSocio,
            @Param("promocionId") Long promocionId);

    @Query(value = """
            WITH millas_dia AS (
                SELECT
                    CAST(mm.created_at AS DATE) AS fecha,
                    COALESCE(SUM(ABS(mm.millas)) FILTER (WHERE mm.tipo = 'ACUMULACION'), 0) AS millas_acumuladas,
                    COALESCE(SUM(ABS(mm.millas)) FILTER (WHERE mm.tipo = 'CANJE'), 0) AS millas_canjeadas
                FROM movimientos_millas mm
                JOIN cuentas_fidelizacion cf ON cf.usuario_id = mm.usuario_id
                LEFT JOIN reservas r ON r.id = mm.reserva_id
                WHERE mm.created_at >= :inicio
                  AND mm.created_at < :finExclusivo
                  AND (CAST(:nivelSocio AS VARCHAR) IS NULL OR cf.nivel = CAST(:nivelSocio AS VARCHAR))
                  AND (CAST(:promocionId AS BIGINT) IS NULL OR r.promocion_id = CAST(:promocionId AS BIGINT))
                GROUP BY CAST(mm.created_at AS DATE)
            ),
            socios_dia AS (
                SELECT
                    CAST(cf.created_at AS DATE) AS fecha,
                    COUNT(cf.usuario_id) AS nuevos_socios
                FROM cuentas_fidelizacion cf
                WHERE cf.created_at >= :inicio
                  AND cf.created_at < :finExclusivo
                  AND (CAST(:nivelSocio AS VARCHAR) IS NULL OR cf.nivel = CAST(:nivelSocio AS VARCHAR))
                GROUP BY CAST(cf.created_at AS DATE)
            ),
            cupones_dia AS (
                SELECT
                    CAST(r.created_at AS DATE) AS fecha,
                    COUNT(r.id) AS usos_cupones
                FROM reservas r
                LEFT JOIN cuentas_fidelizacion cf ON cf.usuario_id = r.usuario_id
                WHERE r.estado = 'CONFIRMADA'
                  AND r.promocion_id IS NOT NULL
                  AND NOT EXISTS (SELECT 1 FROM cupones_reembolso cr WHERE cr.promocion_id = r.promocion_id)
                  AND r.created_at >= :inicio
                  AND r.created_at < :finExclusivo
                  AND (CAST(:nivelSocio AS VARCHAR) IS NULL OR cf.nivel = CAST(:nivelSocio AS VARCHAR))
                  AND (CAST(:promocionId AS BIGINT) IS NULL OR r.promocion_id = CAST(:promocionId AS BIGINT))
                GROUP BY CAST(r.created_at AS DATE)
            ),
            fechas AS (
                SELECT fecha FROM millas_dia
                UNION
                SELECT fecha FROM socios_dia
                UNION
                SELECT fecha FROM cupones_dia
            )
            SELECT
                f.fecha AS fecha,
                COALESCE(md.millas_acumuladas, 0) AS millas_acumuladas,
                COALESCE(md.millas_canjeadas, 0) AS millas_canjeadas,
                COALESCE(sd.nuevos_socios, 0) AS nuevos_socios,
                COALESCE(cd.usos_cupones, 0) AS usos_cupones
            FROM fechas f
            LEFT JOIN millas_dia md ON md.fecha = f.fecha
            LEFT JOIN socios_dia sd ON sd.fecha = f.fecha
            LEFT JOIN cupones_dia cd ON cd.fecha = f.fecha
            ORDER BY f.fecha ASC
            """, nativeQuery = true)
    List<EvolucionDiariaFidelizacionProjection> obtenerEvolucionDiaria(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("nivelSocio") String nivelSocio,
            @Param("promocionId") Long promocionId);

    @Query(value = """
            SELECT
                cf.nivel AS nivel,
                COUNT(cf.usuario_id) AS cantidad_socios
            FROM cuentas_fidelizacion cf
            JOIN usuarios u ON u.id = cf.usuario_id
            WHERE u.activo = TRUE
              AND cf.created_at < :finExclusivo
              AND (CAST(:nivelSocio AS VARCHAR) IS NULL OR cf.nivel = CAST(:nivelSocio AS VARCHAR))
            GROUP BY cf.nivel
            """, nativeQuery = true)
    List<SocioNivelProjection> obtenerSociosPorNivel(
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("nivelSocio") String nivelSocio);

    @Query(value = """
            SELECT
                p.codigo AS codigo,
                p.tipo_descuento AS tipo_descuento,
                p.valor AS valor,
                COUNT(r.id) AS usos_actuales,
                p.usos_maximos AS usos_maximos,
                COALESCE(SUM(r.descuento), 0) AS total_descontado_clp,
                COALESCE(SUM(r.total), 0) AS ingreso_generado_clp
            FROM promociones p
            LEFT JOIN reservas r ON r.promocion_id = p.id
                AND r.estado = 'CONFIRMADA'
                AND r.created_at >= :inicio
                AND r.created_at < :finExclusivo
                AND (CAST(:nivelSocio AS VARCHAR) IS NULL OR EXISTS (
                    SELECT 1 FROM cuentas_fidelizacion cf
                    WHERE cf.usuario_id = r.usuario_id AND cf.nivel = CAST(:nivelSocio AS VARCHAR)
                ))
            WHERE NOT EXISTS (SELECT 1 FROM cupones_reembolso cr WHERE cr.promocion_id = p.id)
              AND (CAST(:promocionId AS BIGINT) IS NULL OR p.id = CAST(:promocionId AS BIGINT))
            GROUP BY p.id, p.codigo, p.tipo_descuento, p.valor, p.usos_maximos
            ORDER BY ingreso_generado_clp DESC, usos_actuales DESC, p.id ASC
            """, nativeQuery = true)
    List<EfectividadPromocionProjection> obtenerEfectividadPromociones(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("nivelSocio") String nivelSocio,
            @Param("promocionId") Long promocionId);

    @Query(value = """
            SELECT
                mm.tipo AS tipo,
                COALESCE(SUM(ABS(mm.millas)), 0) AS millas
            FROM movimientos_millas mm
            JOIN cuentas_fidelizacion cf ON cf.usuario_id = mm.usuario_id
            LEFT JOIN reservas r ON r.id = mm.reserva_id
            WHERE mm.created_at >= :inicio
              AND mm.created_at < :finExclusivo
              AND (CAST(:nivelSocio AS VARCHAR) IS NULL OR cf.nivel = CAST(:nivelSocio AS VARCHAR))
              AND (CAST(:promocionId AS BIGINT) IS NULL OR r.promocion_id = CAST(:promocionId AS BIGINT))
            GROUP BY mm.tipo
            """, nativeQuery = true)
    List<MovimientoTipoProjection> obtenerMovimientosMillasPorTipo(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("nivelSocio") String nivelSocio,
            @Param("promocionId") Long promocionId);

    @Query(value = """
            SELECT
                COUNT(b.id) FILTER (
                    WHERE cf.usuario_id IS NOT NULL
                      AND (CAST(:nivelSocio AS VARCHAR) IS NULL OR cf.nivel = CAST(:nivelSocio AS VARCHAR))
                ) AS boletos_con_socio,
                COUNT(b.id) AS total_boletos
            FROM boletos b
            JOIN reservas r ON r.id = b.reserva_id
            LEFT JOIN cuentas_fidelizacion cf ON cf.usuario_id = r.usuario_id
            WHERE r.estado = 'CONFIRMADA'
              AND r.created_at >= :inicio
              AND r.created_at < :finExclusivo
              AND (CAST(:promocionId AS BIGINT) IS NULL OR r.promocion_id = CAST(:promocionId AS BIGINT))
            """, nativeQuery = true)
    BoletosSocioProjection obtenerBoletosConSocio(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("nivelSocio") String nivelSocio,
            @Param("promocionId") Long promocionId);

    @Query(value = """
            SELECT LEAST(
                (SELECT MIN(CAST(cf.created_at AS DATE)) FROM cuentas_fidelizacion cf),
                (SELECT MIN(CAST(mm.created_at AS DATE)) FROM movimientos_millas mm),
                (SELECT MIN(CAST(r.created_at AS DATE)) FROM reservas r)
            )
            """, nativeQuery = true)
    java.time.LocalDate obtenerFechaMinimaDisponible();
}
