package com.banduairlines.repository;

import com.banduairlines.model.Reserva;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface ReporteGeneralRepository extends JpaRepository<Reserva, Long> {

    interface KpiVentasProjection {
        BigDecimal getIngresosTotales();
        Long getBoletosVendidos();
        BigDecimal getIngresosExtras();
    }

    interface KpiOperacionProjection {
        BigDecimal getLoadFactorPct();
        BigDecimal getPuntualidadOtpPct();
    }

    interface EvolucionDiariaProjection {
        LocalDate getFecha();
        BigDecimal getIngresosClp();
        Long getBoletosVendidos();
    }

    interface IngresoPackProjection {
        String getPack();
        String getClaseCabina();
        Long getBoletos();
        BigDecimal getIngresosClp();
    }

    interface TopRutaProjection {
        String getRutaIata();
        String getOrigenDestino();
        Long getVuelosOperados();
        Long getPasajeros();
        BigDecimal getOcupacionPct();
        BigDecimal getPuntualidadPct();
        BigDecimal getIngresosTotales();
    }

    interface ExtraMetricaProjection {
        String getTipo();
        Long getUnidades();
        BigDecimal getIngresosClp();
    }

    interface EstadoFlotaProjection {
        String getEstado();
        Long getCantidad();
    }

    @Query(value = """
            SELECT
                COALESCE((
                    SELECT SUM(r.total)
                    FROM reservas r
                    WHERE r.estado = 'CONFIRMADA'
                      AND r.created_at >= :inicio AND r.created_at < :finExclusivo
                ), 0) AS ingresos_totales,
                (
                    SELECT COUNT(b.id)
                    FROM boletos b
                    JOIN reservas r2 ON r2.id = b.reserva_id
                    WHERE r2.estado = 'CONFIRMADA'
                      AND r2.created_at >= :inicio AND r2.created_at < :finExclusivo
                ) AS boletos_vendidos,
                COALESCE((
                    SELECT SUM(be.cantidad * be.precio_unitario)
                    FROM boleto_extras be
                    JOIN boletos b ON b.id = be.boleto_id
                    JOIN reservas r3 ON r3.id = b.reserva_id
                    WHERE r3.estado = 'CONFIRMADA'
                      AND r3.created_at >= :inicio AND r3.created_at < :finExclusivo
                ), 0) AS ingresos_extras
            """, nativeQuery = true)
    KpiVentasProjection obtenerKpisVentas(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo);

    @Query(value = """
            WITH vuelos_periodo AS (
                SELECT id, estado
                FROM vuelos
                WHERE salida_programada >= :inicio AND salida_programada < :finExclusivo
                  AND estado <> 'CANCELADO'
            ),
            capacidad AS (
                SELECT COALESCE(SUM(ccv.capacidad), 0) AS asientos_totales
                FROM capacidades_cabina_vuelo ccv
                JOIN vuelos_periodo vp ON vp.id = ccv.vuelo_id
            ),
            ocupados AS (
                SELECT COUNT(b.id) AS asientos_vendidos
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN pasajeros p ON p.id = b.pasajero_id
                JOIN vuelos_periodo vp ON vp.id = b.vuelo_id
                WHERE r.estado = 'CONFIRMADA'
                  AND p.tipo <> 'BEBE'
            )
            SELECT
                COALESCE(ROUND(((SELECT asientos_vendidos FROM ocupados)::NUMERIC
                    / NULLIF((SELECT asientos_totales FROM capacidad), 0)) * 100, 1), 0) AS load_factor_pct,
                COALESCE(ROUND((COUNT(vp.id) FILTER (WHERE vp.estado <> 'RETRASADO')::NUMERIC
                    / NULLIF(COUNT(vp.id), 0)) * 100, 1), 0) AS puntualidad_otp_pct
            FROM vuelos_periodo vp
            """, nativeQuery = true)
    KpiOperacionProjection obtenerKpisOperacion(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo);

    @Query(value = """
            WITH ingresos_dia AS (
                SELECT CAST(r.created_at AS DATE) AS fecha, COALESCE(SUM(r.total), 0) AS ingresos_clp
                FROM reservas r
                WHERE r.estado = 'CONFIRMADA'
                  AND r.created_at >= :inicio AND r.created_at < :finExclusivo
                GROUP BY CAST(r.created_at AS DATE)
            ),
            boletos_dia AS (
                SELECT CAST(r.created_at AS DATE) AS fecha, COUNT(b.id) AS boletos_vendidos
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                WHERE r.estado = 'CONFIRMADA'
                  AND r.created_at >= :inicio AND r.created_at < :finExclusivo
                GROUP BY CAST(r.created_at AS DATE)
            )
            SELECT
                i.fecha AS fecha,
                i.ingresos_clp AS ingresos_clp,
                COALESCE(bd.boletos_vendidos, 0) AS boletos_vendidos
            FROM ingresos_dia i
            LEFT JOIN boletos_dia bd ON bd.fecha = i.fecha
            ORDER BY i.fecha ASC
            """, nativeQuery = true)
    List<EvolucionDiariaProjection> obtenerEvolucionDiaria(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo);

    @Query(value = """
            SELECT
                pt.nombre AS pack,
                tv.clase_cabina AS clase_cabina,
                COUNT(b.id) AS boletos,
                COALESCE(SUM(b.precio_tarifa), 0) AS ingresos_clp
            FROM boletos b
            JOIN reservas r ON r.id = b.reserva_id
            JOIN tarifas_vuelo tv ON tv.id = b.tarifa_vuelo_id
            JOIN packs_tarifarios pt ON pt.id = tv.pack_id
            WHERE r.estado = 'CONFIRMADA'
              AND r.created_at >= :inicio AND r.created_at < :finExclusivo
            GROUP BY pt.nombre, tv.clase_cabina
            ORDER BY ingresos_clp DESC
            """, nativeQuery = true)
    List<IngresoPackProjection> obtenerIngresosPorPack(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo);

    @Query(value = """
            WITH boletos_confirmados AS (
                SELECT b.vuelo_id, b.precio_tarifa, p.tipo AS tipo_pasajero
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN pasajeros p ON p.id = b.pasajero_id
                WHERE r.estado = 'CONFIRMADA'
            )
            SELECT
                ao.codigo_iata || ' → ' || ad.codigo_iata AS ruta_iata,
                ao.ciudad || ' → ' || ad.ciudad AS origen_destino,
                COUNT(DISTINCT v.id) AS vuelos_operados,
                COUNT(bc.vuelo_id) AS pasajeros,
                COALESCE(ROUND(
                    (COUNT(bc.vuelo_id) FILTER (WHERE bc.tipo_pasajero <> 'BEBE')::NUMERIC / NULLIF((
                        SELECT SUM(ccv.capacidad)
                        FROM capacidades_cabina_vuelo ccv
                        JOIN vuelos v2 ON v2.id = ccv.vuelo_id
                        WHERE v2.ruta_id = ru.id
                          AND v2.salida_programada >= :inicio AND v2.salida_programada < :finExclusivo
                          AND v2.estado <> 'CANCELADO'
                    ), 0)) * 100, 1), 0) AS ocupacion_pct,
                COALESCE(ROUND(
                    (COUNT(DISTINCT v.id) FILTER (WHERE v.estado <> 'RETRASADO')::NUMERIC
                     / NULLIF(COUNT(DISTINCT v.id), 0)) * 100, 1), 0) AS puntualidad_pct,
                COALESCE(SUM(bc.precio_tarifa), 0) AS ingresos_totales
            FROM rutas ru
            JOIN aeropuertos ao ON ao.id = ru.origen_id
            JOIN aeropuertos ad ON ad.id = ru.destino_id
            JOIN vuelos v ON v.ruta_id = ru.id
            LEFT JOIN boletos_confirmados bc ON bc.vuelo_id = v.id
            WHERE v.salida_programada >= :inicio AND v.salida_programada < :finExclusivo
              AND v.estado <> 'CANCELADO'
            GROUP BY ru.id, ao.codigo_iata, ad.codigo_iata, ao.ciudad, ad.ciudad
            ORDER BY ingresos_totales DESC
            LIMIT 5
            """, nativeQuery = true)
    List<TopRutaProjection> obtenerTopRutas(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo);

    @Query(value = """
            SELECT
                e.tipo AS tipo,
                COALESCE(SUM(be.cantidad), 0) AS unidades,
                COALESCE(SUM(be.cantidad * be.precio_unitario), 0) AS ingresos_clp
            FROM boleto_extras be
            JOIN extras e ON e.id = be.extra_id
            JOIN boletos b ON b.id = be.boleto_id
            JOIN reservas r ON r.id = b.reserva_id
            WHERE r.estado = 'CONFIRMADA'
              AND r.created_at >= :inicio AND r.created_at < :finExclusivo
            GROUP BY e.tipo
            ORDER BY ingresos_clp DESC
            """, nativeQuery = true)
    List<ExtraMetricaProjection> obtenerIngresosExtras(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo);

    @Query(value = """
            SELECT estado AS estado, COUNT(*) AS cantidad
            FROM aeronaves
            GROUP BY estado
            """, nativeQuery = true)
    List<EstadoFlotaProjection> obtenerEstadoFlota();
}
