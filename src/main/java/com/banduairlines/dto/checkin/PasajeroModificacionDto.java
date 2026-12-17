package com.banduairlines.dto.checkin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PasajeroModificacionDto(
        @NotBlank(message = "Los nombres del pasajero son obligatorios")
        String nombres,

        @NotBlank(message = "Los apellidos del pasajero son obligatorios")
        String apellidos,

        @NotBlank(message = "El asiento es obligatorio")
        @Pattern(regexp = "^[0-9]{1,2}[A-Za-z]$", message = "El asiento debe tener el formato fila y letra, por ejemplo 12A")
        String asiento
) {
}
