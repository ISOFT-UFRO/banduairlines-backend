package com.banduairlines.dto.checkin;

public record CheckinRegistradoDTO(
        String pnr,
        CheckinPasajeroDto[] pasajeros
) {}
