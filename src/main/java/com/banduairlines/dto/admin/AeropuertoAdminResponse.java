package com.banduairlines.dto.admin;

public record AeropuertoAdminResponse(
        Long id,
        String codigoIata,
        String nombre,
        String ciudad,
        String pais,
        String zonaHoraria
) {
}
