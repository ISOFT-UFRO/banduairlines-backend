package com.banduairlines.controller.checkin;

import java.util.List;

import com.banduairlines.dto.checkin.IdentificacionDto;
import org.springframework.web.bind.annotation.*;

import com.banduairlines.dto.checkin.ItinerarioDTO;
import com.banduairlines.service.checkin.ItinerarioReservaService;

@RestController
@RequestMapping("/api/v1/checkin/invitado")
public class ItinerarioReservaController {

    private final ItinerarioReservaService itinerarioReservaService;

    public ItinerarioReservaController(ItinerarioReservaService itinerarioReservaService) {
        this.itinerarioReservaService = itinerarioReservaService;
    }

    @PostMapping("/itinerario")
    public List<ItinerarioDTO> consultarItinerario(@RequestBody IdentificacionDto identificacion) {

        return itinerarioReservaService.consultarItinerario(identificacion.pnr(), identificacion.apellidos());
    }
}
