package com.banduairlines.repository;

import com.banduairlines.model.Reserva;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface ReporteComercialRepository extends JpaRepository<Reserva, Long> {

    interface KpiVentasComercialProjection {
        BigDecimal getIngresosTotalesClp();
        Long getBoletosVendidos();
        BigDecimal getIngresosExtrasClp();
        Long getBoletosConExtras();
    }

    interface OcupacionComercialProjection {
        BigDecimal getOcupacionComercialPct();
        Long getCapacidadTotal();
    }

    interface EvolucionDiariaComercialProjection {
        LocalDate getFecha();
        BigDecimal getIngresosClp();
        Long getBoletosVendidos();
    }

    interface VentaPackCabinaProjection {
        String getEtiqueta();
        Long getCantidadBoletos();
        BigDecimal getIngresosClp();
    }

    interface RutaRentableProjection {
        Long getRutaId();
        String getRutaIata();
        String getOrigenDestino();
        Long getBoletosVendidos();
        BigDecimal getOcupacionPct();
        BigDecimal getIngresoTarifasClp();
        BigDecimal getIngresoExtrasClp();
        BigDecimal getTotalRecaudadoClp();
    }

    interface IngresoExtraComercialProjection {
        String getTipo();
        String getNombre();
        BigDecimal getIngresosClp();
        Long getCantidad();
    }

    @Query(value = """
            WITH boletos_filtrados AS (
                SELECT b.id AS boleto_id, b.precio_tarifa
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN vuelos v ON v.id = b.vuelo_id
                JOIN tarifas_vuelo tv ON tv.id = b.tarifa_vuelo_id
                WHERE r.estado = 'CONFIRMADA'
                  AND r.created_at >= :inicio AND r.created_at < :finExclusivo
                  AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
                  AND (CAST(:packTarifarioId AS BIGINT) IS NULL OR tv.pack_id = CAST(:packTarifarioId AS BIGINT))
            ),
            extras_por_boleto AS (
                SELECT be.boleto_id, COALESCE(SUM(be.cantidad * be.precio_unitario), 0) AS monto_extras
                FROM boleto_extras be
                JOIN boletos_filtrados bf ON bf.boleto_id = be.boleto_id
                GROUP BY be.boleto_id
            )
            SELECT
                COALESCE(SUM(bf.precio_tarifa), 0) + COALESCE(SUM(epb.monto_extras), 0) AS ingresos_totales_clp,
                COUNT(bf.boleto_id) AS boletos_vendidos,
                COALESCE(SUM(epb.monto_extras), 0) AS ingresos_extras_clp,
                COUNT(epb.boleto_id) AS boletos_con_extras
            FROM boletos_filtrados bf
            LEFT JOIN extras_por_boleto epb ON epb.boleto_id = bf.boleto_id
            """, nativeQuery = true)
    KpiVentasComercialProjection obtenerKpisVentas(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId,
            @Param("packTarifarioId") Long packTarifarioId);

    @Query(value = """
            WITH vuelos_periodo AS (
                SELECT v.id
                FROM vuelos v
                WHERE v.salida_programada >= :inicio AND v.salida_programada < :finExclusivo
                  AND v.estado <> 'CANCELADO'
                  AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
            ),
            capacidad AS (
                SELECT COALESCE(SUM(ccv.capacidad), 0) AS total_asientos
                FROM capacidades_cabina_vuelo ccv
                JOIN vuelos_periodo vp ON vp.id = ccv.vuelo_id
            ),
            ocupados AS (
                SELECT COUNT(b.id) AS asientos_ocupados
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN pasajeros p ON p.id = b.pasajero_id
                JOIN tarifas_vuelo tv ON tv.id = b.tarifa_vuelo_id
                JOIN vuelos_periodo vp ON vp.id = b.vuelo_id
                WHERE r.estado = 'CONFIRMADA'
                  AND p.tipo <> 'BEBE'
                  AND (CAST(:packTarifarioId AS BIGINT) IS NULL OR tv.pack_id = CAST(:packTarifarioId AS BIGINT))
            )
            SELECT
                COALESCE(ROUND(((SELECT asientos_ocupados FROM ocupados)::NUMERIC
                    / NULLIF((SELECT total_asientos FROM capacidad), 0)) * 100, 1), 0) AS ocupacion_comercial_pct,
                (SELECT total_asientos FROM capacidad) AS capacidad_total
            """, nativeQuery = true)
    OcupacionComercialProjection obtenerOcupacionComercial(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId,
            @Param("packTarifarioId") Long packTarifarioId);

    @Query(value = """
            WITH boletos_filtrados AS (
                SELECT
                    b.id AS boleto_id,
                    CAST(r.created_at AS DATE) AS fecha,
                    b.precio_tarifa
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN vuelos v ON v.id = b.vuelo_id
                JOIN tarifas_vuelo tv ON tv.id = b.tarifa_vuelo_id
                WHERE r.estado = 'CONFIRMADA'
                  AND r.created_at >= :inicio AND r.created_at < :finExclusivo
                  AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
                  AND (CAST(:packTarifarioId AS BIGINT) IS NULL OR tv.pack_id = CAST(:packTarifarioId AS BIGINT))
            ),
            extras_por_boleto AS (
                SELECT be.boleto_id, COALESCE(SUM(be.cantidad * be.precio_unitario), 0) AS monto_extras
                FROM boleto_extras be
                JOIN boletos_filtrados bf ON bf.boleto_id = be.boleto_id
                GROUP BY be.boleto_id
            )
            SELECT
                bf.fecha AS fecha,
                COALESCE(SUM(bf.precio_tarifa), 0) + COALESCE(SUM(epb.monto_extras), 0) AS ingresos_clp,
                COUNT(bf.boleto_id) AS boletos_vendidos
            FROM boletos_filtrados bf
            LEFT JOIN extras_por_boleto epb ON epb.boleto_id = bf.boleto_id
            GROUP BY bf.fecha
            ORDER BY bf.fecha ASC
            """, nativeQuery = true)
    List<EvolucionDiariaComercialProjection> obtenerEvolucionDiaria(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId,
            @Param("packTarifarioId") Long packTarifarioId);

    @Query(value = """
            WITH boletos_filtrados AS (
                SELECT
                    b.id AS boleto_id,
                    pt.nombre AS pack_nombre,
                    tv.clase_cabina AS clase_cabina,
                    b.precio_tarifa
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN vuelos v ON v.id = b.vuelo_id
                JOIN tarifas_vuelo tv ON tv.id = b.tarifa_vuelo_id
                JOIN packs_tarifarios pt ON pt.id = tv.pack_id
                WHERE r.estado = 'CONFIRMADA'
                  AND r.created_at >= :inicio AND r.created_at < :finExclusivo
                  AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
                  AND (CAST(:packTarifarioId AS BIGINT) IS NULL OR tv.pack_id = CAST(:packTarifarioId AS BIGINT))
            ),
            extras_por_boleto AS (
                SELECT be.boleto_id, COALESCE(SUM(be.cantidad * be.precio_unitario), 0) AS monto_extras
                FROM boleto_extras be
                JOIN boletos_filtrados bf ON bf.boleto_id = be.boleto_id
                GROUP BY be.boleto_id
            )
            SELECT
                bf.pack_nombre || ' / ' ||
                    CASE bf.clase_cabina
                        WHEN 'ECONOMY' THEN 'Economy'
                        WHEN 'PREMIUM_ECONOMY' THEN 'Premium Economy'
                        WHEN 'BUSINESS' THEN 'Business'
                        ELSE bf.clase_cabina
                    END AS etiqueta,
                COUNT(bf.boleto_id) AS cantidad_boletos,
                COALESCE(SUM(bf.precio_tarifa), 0) + COALESCE(SUM(epb.monto_extras), 0) AS ingresos_clp
            FROM boletos_filtrados bf
            LEFT JOIN extras_por_boleto epb ON epb.boleto_id = bf.boleto_id
            GROUP BY bf.pack_nombre, bf.clase_cabina
            ORDER BY ingresos_clp DESC, cantidad_boletos DESC
            """, nativeQuery = true)
    List<VentaPackCabinaProjection> obtenerVentasPorPackYCabina(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId,
            @Param("packTarifarioId") Long packTarifarioId);

    @Query(value = """
            WITH boletos_filtrados AS (
                SELECT
                    b.id AS boleto_id,
                    v.ruta_id,
                    b.precio_tarifa
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN vuelos v ON v.id = b.vuelo_id
                JOIN tarifas_vuelo tv ON tv.id = b.tarifa_vuelo_id
                WHERE r.estado = 'CONFIRMADA'
                  AND r.created_at >= :inicio AND r.created_at < :finExclusivo
                  AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
                  AND (CAST(:packTarifarioId AS BIGINT) IS NULL OR tv.pack_id = CAST(:packTarifarioId AS BIGINT))
            ),
            extras_por_boleto AS (
                SELECT be.boleto_id, COALESCE(SUM(be.cantidad * be.precio_unitario), 0) AS monto_extras
                FROM boleto_extras be
                JOIN boletos_filtrados bf ON bf.boleto_id = be.boleto_id
                GROUP BY be.boleto_id
            ),
            ventas_ruta AS (
                SELECT
                    bf.ruta_id,
                    COUNT(bf.boleto_id) AS boletos_vendidos,
                    COALESCE(SUM(bf.precio_tarifa), 0) AS ingreso_tarifas_clp,
                    COALESCE(SUM(epb.monto_extras), 0) AS ingreso_extras_clp
                FROM boletos_filtrados bf
                LEFT JOIN extras_por_boleto epb ON epb.boleto_id = bf.boleto_id
                GROUP BY bf.ruta_id
            ),
            capacidad_ruta AS (
                SELECT v.ruta_id, COALESCE(SUM(ccv.capacidad), 0) AS total_asientos
                FROM capacidades_cabina_vuelo ccv
                JOIN vuelos v ON v.id = ccv.vuelo_id
                WHERE v.salida_programada >= :inicio AND v.salida_programada < :finExclusivo
                  AND v.estado <> 'CANCELADO'
                  AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
                GROUP BY v.ruta_id
            ),
            ocupados_ruta AS (
                SELECT v.ruta_id, COUNT(b.id) AS asientos_ocupados
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN pasajeros p ON p.id = b.pasajero_id
                JOIN vuelos v ON v.id = b.vuelo_id
                JOIN tarifas_vuelo tv ON tv.id = b.tarifa_vuelo_id
                WHERE r.estado = 'CONFIRMADA'
                  AND p.tipo <> 'BEBE'
                  AND v.salida_programada >= :inicio AND v.salida_programada < :finExclusivo
                  AND v.estado <> 'CANCELADO'
                  AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
                  AND (CAST(:packTarifarioId AS BIGINT) IS NULL OR tv.pack_id = CAST(:packTarifarioId AS BIGINT))
                GROUP BY v.ruta_id
            )
            SELECT
                ru.id AS ruta_id,
                ao.codigo_iata || ' → ' || ad.codigo_iata AS ruta_iata,
                ao.ciudad || ' → ' || ad.ciudad AS origen_destino,
                vr.boletos_vendidos AS boletos_vendidos,
                COALESCE(ROUND(
                    (COALESCE(or2.asientos_ocupados, 0)::NUMERIC / NULLIF(COALESCE(cr.total_asientos, 0), 0)) * 100, 1
                ), 0) AS ocupacion_pct,
                vr.ingreso_tarifas_clp AS ingreso_tarifas_clp,
                vr.ingreso_extras_clp AS ingreso_extras_clp,
                vr.ingreso_tarifas_clp + vr.ingreso_extras_clp AS total_recaudado_clp
            FROM ventas_ruta vr
            JOIN rutas ru ON ru.id = vr.ruta_id
            JOIN aeropuertos ao ON ao.id = ru.origen_id
            JOIN aeropuertos ad ON ad.id = ru.destino_id
            LEFT JOIN capacidad_ruta cr ON cr.ruta_id = ru.id
            LEFT JOIN ocupados_ruta or2 ON or2.ruta_id = ru.id
            ORDER BY total_recaudado_clp DESC, vr.boletos_vendidos DESC
            LIMIT 5
            """, nativeQuery = true)
    List<RutaRentableProjection> obtenerRutasRentables(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId,
            @Param("packTarifarioId") Long packTarifarioId);

    @Query(value = """
            SELECT
                e.tipo AS tipo,
                e.nombre AS nombre,
                COALESCE(SUM(be.cantidad * be.precio_unitario), 0) AS ingresos_clp,
                COALESCE(SUM(be.cantidad), 0) AS cantidad
            FROM boleto_extras be
            JOIN extras e ON e.id = be.extra_id
            JOIN boletos b ON b.id = be.boleto_id
            JOIN reservas r ON r.id = b.reserva_id
            JOIN vuelos v ON v.id = b.vuelo_id
            JOIN tarifas_vuelo tv ON tv.id = b.tarifa_vuelo_id
            WHERE r.estado = 'CONFIRMADA'
              AND r.created_at >= :inicio AND r.created_at < :finExclusivo
              AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
              AND (CAST(:packTarifarioId AS BIGINT) IS NULL OR tv.pack_id = CAST(:packTarifarioId AS BIGINT))
            GROUP BY e.id, e.tipo, e.nombre
            ORDER BY ingresos_clp DESC, cantidad DESC
            """, nativeQuery = true)
    List<IngresoExtraComercialProjection> obtenerIngresosPorExtras(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId,
            @Param("packTarifarioId") Long packTarifarioId);

    @Query(value = """
            SELECT MIN(CAST(r.created_at AS DATE))
            FROM reservas r
            WHERE r.estado = 'CONFIRMADA'
            """, nativeQuery = true)
    java.time.LocalDate obtenerFechaMinimaDisponible();
}
