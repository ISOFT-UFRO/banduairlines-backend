package com.banduairlines.dto.checkin;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record CredencialesReservaRequest(
    @JsonProperty("correo_electronico")
    @NotBlank(message = "el correo electrónico es obligatorio")
    @Email(message = "el correo electrónico no es válido")
    String correoElectronico,

    @JsonProperty("codigo_pnr")
    @NotBlank(message = "el código de reserva es obligatorio")
    String codigoPnr
) {}
