package com.banduairlines.dto.checkin;

import java.time.LocalDateTime;

import com.banduairlines.model.enums.EstadoVuelo;
import com.fasterxml.jackson.annotation.JsonProperty;

public record ItinerarioDTO(
        @JsonProperty("codigo_vuelo") String codigoVuelo,
        @JsonProperty("salida_programada") LocalDateTime salidaProgramada,
        @JsonProperty("llegada_programa") LocalDateTime llegadaProgramada,
        EstadoVuelo estado,
        @JsonProperty("retraso_minutos") int retrasoMinutos,
        TramoDTO tramo
) {
    public record TramoDTO(
            @JsonProperty("codigo_origen") String codigoOrigen,
            @JsonProperty("codigo_destino") String codigoDestino
    ) {
    }
}
