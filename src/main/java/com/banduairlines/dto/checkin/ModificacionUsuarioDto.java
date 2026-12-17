package com.banduairlines.dto.checkin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record ModificacionUsuarioDto(
        @NotEmpty(message = "Debe indicar al menos un pasajero")
        List<@Valid @NotNull(message = "El pasajero no puede ser nulo") PasajeroModificacionDto> pasajeros
) {
}
