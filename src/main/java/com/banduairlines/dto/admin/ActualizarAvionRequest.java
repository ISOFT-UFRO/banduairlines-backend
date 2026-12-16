package com.banduairlines.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ActualizarAvionRequest(
        @NotBlank(message = "La matrícula es obligatoria")
        @Size(max = 15, message = "La matrícula no puede superar los 15 caracteres")
        String matricula,

        @NotBlank(message = "El modelo es obligatorio")
        @Size(max = 60, message = "El modelo no puede superar los 60 caracteres")
        String modelo) {
}
