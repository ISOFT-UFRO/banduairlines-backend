package com.banduairlines.dto.checkin;

import jakarta.validation.constraints.NotBlank;

public record IdentificacionDto(
        @NotBlank(message = "El código de reserva es obligatorio")
        String pnr,

        @NotBlank(message = "Los apellidos son obligatorios")
        String apellidos
) {
}
