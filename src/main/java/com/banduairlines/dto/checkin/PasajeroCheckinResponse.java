package com.banduairlines.dto.checkin;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PasajeroCheckinResponse(
        String nombres,
        String apellidos,
        @JsonProperty("check_in") boolean checkIn
) {
}
