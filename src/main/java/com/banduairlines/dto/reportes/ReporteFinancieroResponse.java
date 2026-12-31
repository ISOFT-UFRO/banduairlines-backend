package com.banduairlines.dto.reportes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Consolidado del reporte financiero, pagos Flow y gestión de devoluciones")
public record ReporteFinancieroResponse(
        LocalDate desde,
        LocalDate hasta,
        LocalDate fechaMinimaDisponible,
        String pasarela,
        String estadoPago,
        List<String> pasarelasDisponibles,
        Kpis kpis,
        List<EvolucionDiaria> evolucionDiaria,
        List<ParticipacionMedioPago> participacionMediosPago,
        List<ConciliacionTransaccion> conciliacionTransacciones,
        GestionDevoluciones gestionDevoluciones
) {
    public record Kpis(
            BigDecimal recaudacionConfirmadaClp,
            BigDecimal deltaRecaudacionPct,
            long pagosProcesados,
            BigDecimal deltaPagosPct,
            BigDecimal tasaExitoPagoPct,
            BigDecimal deltaTasaExitoPct,
            BigDecimal reembolsosYCuponesClp,
            BigDecimal deltaReembolsosPct,
            long cuponesEmitidos,
            long reservasExpiradas,
            BigDecimal deltaExpiradasPct,
            BigDecimal montoExpiradoClp
    ) {}

    public record EvolucionDiaria(
            LocalDate fecha,
            BigDecimal confirmadosClp,
            BigDecimal pendientesExpiradosClp,
            BigDecimal rechazadosClp,
            long transaccionesConfirmadas,
            long transaccionesTotales,
            long reservasExpiradas
    ) {}

    public record ParticipacionMedioPago(
            String medioPago,
            BigDecimal montoClp,
            BigDecimal porcentaje,
            long cantidad
    ) {}

    public record ConciliacionTransaccion(
            String ordenFlow,
            String codigoReserva,
            String fechaHora,
            String medioPago,
            BigDecimal montoClp,
            String estado,
            String resultado
    ) {}

    public record GestionDevoluciones(
            long cuponesEmitidosCantidad,
            BigDecimal cuponesEmitidosClp,
            long cuponesUtilizadosCantidad,
            BigDecimal cuponesUtilizadosClp,
            BigDecimal porcentajeCanjeados,
            BigDecimal porcentajeVigentes,
            List<MotivoReembolso> motivosReembolso
    ) {}

    public record MotivoReembolso(
            String motivo,
            BigDecimal porcentaje,
            long cantidad
    ) {}
}
