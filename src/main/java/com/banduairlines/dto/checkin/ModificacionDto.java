package com.banduairlines.dto.checkin;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record ModificacionDto(
        @NotBlank(message = "El código de reserva es obligatorio")
        String pnr,

        @NotBlank(message = "Los apellidos son obligatorios")
        String apellidos,

        @NotEmpty(message = "Debe indicar al menos un pasajero")
        List<@Valid @NotNull(message = "El pasajero no puede ser nulo") PasajeroModificacionDto> pasajeros
) {
}
