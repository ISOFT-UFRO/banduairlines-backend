package com.banduairlines.dto.checkin;

import java.time.OffsetDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CancelacionResponse(
    @JsonProperty("codigo_pnr") String codigoPnr,
    @JsonProperty("estado_reserva") String estadoReserva,
    @JsonProperty("cancelada_en") OffsetDateTime canceladaEn,
    @JsonProperty("cupones") List<CuponReembolsoResponse> cupones,
    @JsonProperty("pasajeros") List<PasajeroCancelacionResponse> pasajeros
) {}
