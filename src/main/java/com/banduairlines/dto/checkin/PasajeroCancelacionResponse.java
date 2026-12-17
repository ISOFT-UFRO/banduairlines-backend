package com.banduairlines.dto.checkin;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PasajeroCancelacionResponse(
    @JsonProperty("pasajero_id") Long pasajeroId,
    @JsonProperty("nombres") String nombres,
    @JsonProperty("apellidos") String apellidos,
    @JsonProperty("tipo") String tipo,
    @JsonProperty("recibe_cupon") boolean recibeCupon,
    @JsonProperty("motivo") String motivo
) {}
