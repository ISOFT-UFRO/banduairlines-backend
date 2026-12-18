package com.banduairlines.dto.checkin;

import jakarta.validation.constraints.NotBlank;

public record PasajerosUsuarioDto(
        @NotBlank(message = "El código de reserva es obligatorio")
        String pnr
) {
}
