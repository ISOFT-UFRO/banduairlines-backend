package com.banduairlines.dto.checkin;

import java.time.OffsetDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;


public record CondicionesCancelacionResponse(
    @JsonProperty("codigo_pnr") String codigoPnr,
    @JsonProperty("estado_reserva") String estadoReserva,
    @JsonProperty("correo_contacto") String correoContacto,
    @JsonProperty("cancelable") boolean cancelable,
    @JsonProperty("motivo") String motivo,
    @JsonProperty("salida_primer_tramo") OffsetDateTime salidaPrimerTramo,
    @JsonProperty("limite_cupones") OffsetDateTime limiteCupones,
    @JsonProperty("cupones_a_emitir") int cuponesAEmitir,
    @JsonProperty("tramos") List<TramoCancelacionResponse> tramos,
    @JsonProperty("pasajeros") List<PasajeroCancelacionResponse> pasajeros
) {}
