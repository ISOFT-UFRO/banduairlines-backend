package com.banduairlines.repository;

import com.banduairlines.model.Vuelo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface ReporteOperacionalRepository extends JpaRepository<Vuelo, Long> {

    interface KpiOperacionalProjection {
        BigDecimal getPuntualidadOtpPct();
        BigDecimal getOcupacionPct();
        Long getVuelosOperados();
        Long getPasajerosTransportados();
    }

    interface FlotaEstadoProjection {
        String getEstado();
        Long getCantidad();
    }

    interface EvolucionDiariaProjection {
        LocalDate getFecha();
        BigDecimal getPuntualidadOtpPct();
        BigDecimal getRetrasoPromedioMin();
        Long getVuelosOperados();
        Long getPasajeros();
    }

    interface EstadoVueloProjection {
        String getEstado();
        Long getCantidad();
    }

    interface RutaOperacionalProjection {
        Long getRutaId();
        String getRutaIata();
        String getOrigenDestino();
        Long getVuelos();
        BigDecimal getOcupacionPct();
        Long getPasajeros();
        BigDecimal getPuntualidadOtpPct();
        BigDecimal getRetrasoPromedioMin();
    }

    interface MotivoRetrasoProjection {
        String getMotivo();
        Long getMinutosAcumulados();
        Long getCantidadEventos();
    }

    interface EventoOrigenProjection {
        String getOrigen();
        Long getCantidad();
    }

    @Query(value = """
            WITH vuelos_base AS (
                SELECT
                    v.id,
                    COALESCE(sv.estado_actual, v.estado) AS estado_efectivo,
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
                  AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
            ),
            vuelos_operados AS (
                SELECT id, fue_retrasado
                FROM vuelos_base
                WHERE estado_efectivo <> 'CANCELADO'
            ),
            capacidad AS (
                SELECT COALESCE(SUM(ccv.capacidad), 0) AS total_asientos
                FROM capacidades_cabina_vuelo ccv
                JOIN vuelos_operados vo ON vo.id = ccv.vuelo_id
                WHERE (CAST(:claseCabina AS VARCHAR) IS NULL OR ccv.clase_cabina = CAST(:claseCabina AS VARCHAR))
            ),
            pasajeros AS (
                SELECT
                    COUNT(b.id) AS total_pasajeros,
                    COUNT(b.id) FILTER (WHERE p.tipo <> 'BEBE') AS asientos_ocupados
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN pasajeros p ON p.id = b.pasajero_id
                JOIN tarifas_vuelo tv ON tv.id = b.tarifa_vuelo_id
                JOIN vuelos_operados vo ON vo.id = b.vuelo_id
                WHERE r.estado = 'CONFIRMADA'
                  AND (CAST(:claseCabina AS VARCHAR) IS NULL OR tv.clase_cabina = CAST(:claseCabina AS VARCHAR))
            )
            SELECT
                COALESCE(ROUND(
                    (COUNT(vo.id) FILTER (WHERE NOT vo.fue_retrasado)::NUMERIC / NULLIF(COUNT(vo.id), 0)) * 100, 1
                ), 0) AS puntualidad_otp_pct,
                COALESCE(ROUND(
                    ((SELECT asientos_ocupados FROM pasajeros)::NUMERIC
                     / NULLIF((SELECT total_asientos FROM capacidad), 0)) * 100, 1
                ), 0) AS ocupacion_pct,
                COUNT(vo.id) AS vuelos_operados,
                (SELECT total_pasajeros FROM pasajeros) AS pasajeros_transportados
            FROM vuelos_operados vo
            """, nativeQuery = true)
    KpiOperacionalProjection obtenerKpis(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId,
            @Param("claseCabina") String claseCabina);

    @Query(value = """
            SELECT estado AS estado, COUNT(*) AS cantidad
            FROM aeronaves
            GROUP BY estado
            """, nativeQuery = true)
    List<FlotaEstadoProjection> obtenerEstadoFlota();

    @Query(value = """
            WITH vuelos_base AS (
                SELECT
                    v.id,
                    CAST(v.salida_programada AS DATE) AS fecha,
                    COALESCE(sv.estado_actual, v.estado) AS estado_efectivo,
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
                  AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
            ),
            vuelos_operados AS (
                SELECT id, fecha, fue_retrasado, retraso_minutos
                FROM vuelos_base
                WHERE estado_efectivo <> 'CANCELADO'
            ),
            pasajeros_dia AS (
                SELECT vo.fecha, COUNT(b.id) AS total_pasajeros
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN tarifas_vuelo tv ON tv.id = b.tarifa_vuelo_id
                JOIN vuelos_operados vo ON vo.id = b.vuelo_id
                WHERE r.estado = 'CONFIRMADA'
                  AND (CAST(:claseCabina AS VARCHAR) IS NULL OR tv.clase_cabina = CAST(:claseCabina AS VARCHAR))
                GROUP BY vo.fecha
            )
            SELECT
                vo.fecha AS fecha,
                COALESCE(ROUND(
                    (COUNT(vo.id) FILTER (WHERE NOT vo.fue_retrasado)::NUMERIC / NULLIF(COUNT(vo.id), 0)) * 100, 1
                ), 0) AS puntualidad_otp_pct,
                COALESCE(ROUND(AVG(vo.retraso_minutos)::NUMERIC, 1), 0) AS retraso_promedio_min,
                COUNT(vo.id) AS vuelos_operados,
                COALESCE(pd.total_pasajeros, 0) AS pasajeros
            FROM vuelos_operados vo
            LEFT JOIN pasajeros_dia pd ON pd.fecha = vo.fecha
            GROUP BY vo.fecha, pd.total_pasajeros
            ORDER BY vo.fecha ASC
            """, nativeQuery = true)
    List<EvolucionDiariaProjection> obtenerEvolucionDiaria(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId,
            @Param("claseCabina") String claseCabina);

    @Query(value = """
            SELECT
                COALESCE(sv.estado_actual, v.estado) AS estado,
                COUNT(*) AS cantidad
            FROM vuelos v
            LEFT JOIN seguimiento_vuelo sv ON sv.vuelo_id = v.id
            WHERE v.salida_programada >= :inicio
              AND v.salida_programada < :finExclusivo
              AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
            GROUP BY COALESCE(sv.estado_actual, v.estado)
            ORDER BY cantidad DESC
            """, nativeQuery = true)
    List<EstadoVueloProjection> obtenerDesgloseEstados(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId);

    @Query(value = """
            WITH vuelos_operados AS (
                SELECT
                    v.id,
                    v.ruta_id,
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
                  AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
            ),
            capacidad_ruta AS (
                SELECT vo.ruta_id, COALESCE(SUM(ccv.capacidad), 0) AS total_asientos
                FROM capacidades_cabina_vuelo ccv
                JOIN vuelos_operados vo ON vo.id = ccv.vuelo_id
                WHERE (CAST(:claseCabina AS VARCHAR) IS NULL OR ccv.clase_cabina = CAST(:claseCabina AS VARCHAR))
                GROUP BY vo.ruta_id
            ),
            pasajeros_ruta AS (
                SELECT
                    vo.ruta_id,
                    COUNT(b.id) AS total_pasajeros,
                    COUNT(b.id) FILTER (WHERE p.tipo <> 'BEBE') AS asientos_ocupados
                FROM boletos b
                JOIN reservas r ON r.id = b.reserva_id
                JOIN pasajeros p ON p.id = b.pasajero_id
                JOIN tarifas_vuelo tv ON tv.id = b.tarifa_vuelo_id
                JOIN vuelos_operados vo ON vo.id = b.vuelo_id
                WHERE r.estado = 'CONFIRMADA'
                  AND (CAST(:claseCabina AS VARCHAR) IS NULL OR tv.clase_cabina = CAST(:claseCabina AS VARCHAR))
                GROUP BY vo.ruta_id
            )
            SELECT
                ru.id AS ruta_id,
                ao.codigo_iata || ' → ' || ad.codigo_iata AS ruta_iata,
                ao.ciudad || ' → ' || ad.ciudad AS origen_destino,
                COUNT(vo.id) AS vuelos,
                COALESCE(ROUND(
                    (COALESCE(pr.asientos_ocupados, 0)::NUMERIC / NULLIF(COALESCE(cr.total_asientos, 0), 0)) * 100, 1
                ), 0) AS ocupacion_pct,
                COALESCE(pr.total_pasajeros, 0) AS pasajeros,
                COALESCE(ROUND(
                    (COUNT(vo.id) FILTER (WHERE NOT vo.fue_retrasado)::NUMERIC / NULLIF(COUNT(vo.id), 0)) * 100, 1
                ), 0) AS puntualidad_otp_pct,
                COALESCE(ROUND(AVG(vo.retraso_minutos)::NUMERIC, 1), 0) AS retraso_promedio_min
            FROM rutas ru
            JOIN aeropuertos ao ON ao.id = ru.origen_id
            JOIN aeropuertos ad ON ad.id = ru.destino_id
            JOIN vuelos_operados vo ON vo.ruta_id = ru.id
            LEFT JOIN capacidad_ruta cr ON cr.ruta_id = ru.id
            LEFT JOIN pasajeros_ruta pr ON pr.ruta_id = ru.id
            GROUP BY ru.id, ao.codigo_iata, ad.codigo_iata, ao.ciudad, ad.ciudad,
                     cr.total_asientos, pr.total_pasajeros, pr.asientos_ocupados
            ORDER BY vuelos DESC, pasajeros DESC
            LIMIT 5
            """, nativeQuery = true)
    List<RutaOperacionalProjection> obtenerRendimientoPorRuta(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId,
            @Param("claseCabina") String claseCabina);

    @Query(value = """
            SELECT
                COALESCE(NULLIF(TRIM(ee.motivo), ''), 'Sin motivo especificado') AS motivo,
                COALESCE(SUM(ee.retraso_minutos), 0) AS minutos_acumulados,
                COUNT(ee.id) AS cantidad_eventos
            FROM evento_estado ee
            JOIN seguimiento_vuelo sv ON sv.id = ee.seguimiento_vuelo_id
            JOIN vuelos v ON v.id = sv.vuelo_id
            WHERE v.salida_programada >= :inicio
              AND v.salida_programada < :finExclusivo
              AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
              AND (ee.estado_nuevo = 'RETRASADO' OR COALESCE(ee.retraso_minutos, 0) > 0)
            GROUP BY COALESCE(NULLIF(TRIM(ee.motivo), ''), 'Sin motivo especificado')
            ORDER BY minutos_acumulados DESC, cantidad_eventos DESC
            LIMIT 5
            """, nativeQuery = true)
    List<MotivoRetrasoProjection> obtenerMotivosRetraso(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId);

    @Query(value = """
            SELECT
                ee.origen AS origen,
                COUNT(ee.id) AS cantidad
            FROM evento_estado ee
            JOIN seguimiento_vuelo sv ON sv.id = ee.seguimiento_vuelo_id
            JOIN vuelos v ON v.id = sv.vuelo_id
            WHERE v.salida_programada >= :inicio
              AND v.salida_programada < :finExclusivo
              AND (CAST(:rutaId AS BIGINT) IS NULL OR v.ruta_id = CAST(:rutaId AS BIGINT))
            GROUP BY ee.origen
            """, nativeQuery = true)
    List<EventoOrigenProjection> obtenerResumenEventosCambioEstado(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId);

    @Query(value = """
            SELECT
                v.codigo_vuelo AS codigo_vuelo,
                ao.codigo_iata AS origen,
                ad.codigo_iata AS destino,
                v.salida_programada AS salida_programada,
                COALESCE((
                    SELECT COUNT(b.id)
                    FROM boletos b
                    JOIN reservas r ON r.id = b.reserva_id
                    JOIN pasajeros p ON p.id = b.pasajero_id
                    WHERE b.vuelo_id = v.id
                      AND r.estado = 'CONFIRMADA'
                      AND p.tipo <> 'BEBE'
                ), 0) AS asientos_ocupados,
                COALESCE((
                    SELECT SUM(ccv.capacidad)
                    FROM capacidades_cabina_vuelo ccv
                    WHERE ccv.vuelo_id = v.id
                ), 0) AS capacidad
            FROM vuelos v
            JOIN rutas ru ON ru.id = v.ruta_id
            JOIN aeropuertos ao ON ao.id = ru.origen_id
            JOIN aeropuertos ad ON ad.id = ru.destino_id
            WHERE v.salida_programada >= :inicio
              AND v.salida_programada < :finExclusivo
              AND v.estado <> 'CANCELADO'
            ORDER BY v.salida_programada ASC
            """, nativeQuery = true)
    List<com.banduairlines.dto.reportes.OcupacionVueloProjection> resumirOcupacion(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo);

    @Query(value = """
            SELECT
                CAST(COALESCE(p.fecha_pago, p.created_at) AS DATE) AS fecha,
                p.moneda AS moneda,
                COALESCE(SUM(p.monto), 0) AS ingresos,
                COUNT(*) AS pagos
            FROM pagos p
            WHERE p.estado = 'PAGADO'
              AND COALESCE(p.fecha_pago, p.created_at) >= :inicio
              AND COALESCE(p.fecha_pago, p.created_at) < :finExclusivo
            GROUP BY CAST(COALESCE(p.fecha_pago, p.created_at) AS DATE), p.moneda
            ORDER BY fecha ASC, moneda ASC
            """, nativeQuery = true)
    List<com.banduairlines.dto.reportes.IngresoDiarioProjection> obtenerIngresosDiariosPorMoneda(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo);

    @Query(value = """
            SELECT COALESCE(SUM(ccv.capacidad), 0)
            FROM capacidades_cabina_vuelo ccv
            JOIN vuelos v ON v.id = ccv.vuelo_id
            JOIN rutas ru ON ru.id = v.ruta_id
            JOIN aeropuertos ao ON ao.id = ru.origen_id
            JOIN aeropuertos ad ON ad.id = ru.destino_id
            WHERE v.estado <> 'CANCELADO'
              AND (CAST(:inicio AS TIMESTAMP) IS NULL OR v.salida_programada >= CAST(:inicio AS TIMESTAMP))
              AND (CAST(:finExclusivo AS TIMESTAMP) IS NULL OR v.salida_programada < CAST(:finExclusivo AS TIMESTAMP))
              AND (CAST(:rutaId AS BIGINT) IS NULL OR ru.id = CAST(:rutaId AS BIGINT))
              AND (CAST(:origenIata AS VARCHAR) IS NULL OR UPPER(ao.codigo_iata) = CAST(:origenIata AS VARCHAR))
              AND (CAST(:destinoIata AS VARCHAR) IS NULL OR UPPER(ad.codigo_iata) = CAST(:destinoIata AS VARCHAR))
              AND (CAST(:claseCabina AS VARCHAR) IS NULL OR ccv.clase_cabina = CAST(:claseCabina AS VARCHAR))
            """, nativeQuery = true)
    Long sumarCapacidadAsientosReportes(
            @Param("inicio") LocalDateTime inicio,
            @Param("finExclusivo") LocalDateTime finExclusivo,
            @Param("rutaId") Long rutaId,
            @Param("origenIata") String origenIata,
            @Param("destinoIata") String destinoIata,
            @Param("claseCabina") String claseCabina);

    @Query(value = """
            SELECT MIN(CAST(v.salida_programada AS DATE))
            FROM vuelos v
            """, nativeQuery = true)
    java.time.LocalDate obtenerFechaMinimaDisponible();
}
