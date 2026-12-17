package com.banduairlines.dto.checkin;

import java.time.OffsetDateTime;

import com.fasterxml.jackson.annotation.JsonProperty;


public record TramoCancelacionResponse(
    @JsonProperty("orden_tramo") Integer ordenTramo,
    @JsonProperty("sentido") String sentido,
    @JsonProperty("codigo_vuelo") String codigoVuelo,
    @JsonProperty("origen_iata") String origenIata,
    @JsonProperty("origen_ciudad") String origenCiudad,
    @JsonProperty("destino_iata") String destinoIata,
    @JsonProperty("destino_ciudad") String destinoCiudad,
    @JsonProperty("salida_programada") OffsetDateTime salidaProgramada,
    @JsonProperty("llegada_programada") OffsetDateTime llegadaProgramada,
    @JsonProperty("pack") String pack
) {}
