package com.banduairlines.dto.checkin;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CuponReembolsoResponse(
    @JsonProperty("codigo_cupon") String codigoCupon,
    @JsonProperty("pasajero_id") Long pasajeroId,
    @JsonProperty("nombres") String nombres,
    @JsonProperty("apellidos") String apellidos,
    @JsonProperty("porcentaje_descuento") BigDecimal porcentajeDescuento,
    @JsonProperty("vigente_desde") OffsetDateTime vigenteDesde,
    @JsonProperty("vigente_hasta") OffsetDateTime vigenteHasta,
    @JsonProperty("utilizado") boolean utilizado
) {}
