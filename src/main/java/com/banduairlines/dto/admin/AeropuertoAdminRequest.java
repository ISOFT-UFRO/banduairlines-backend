package com.banduairlines.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AeropuertoAdminRequest(
        @NotBlank(message = "El código IATA es obligatorio")
        @Pattern(regexp = "^[A-Z]{3}$", message = "El código IATA debe contener 3 letras mayúsculas")
        String codigoIata,

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120, message = "El nombre no puede superar los 120 caracteres")
        String nombre,

        @NotBlank(message = "La ciudad es obligatoria")
        @Size(max = 80, message = "La ciudad no puede superar los 80 caracteres")
        String ciudad,

        @NotBlank(message = "El país es obligatorio")
        @Size(max = 60, message = "El país no puede superar los 60 caracteres")
        String pais,

        @Size(max = 40, message = "La zona horaria no puede superar los 40 caracteres")
        String zonaHoraria
) {
}
