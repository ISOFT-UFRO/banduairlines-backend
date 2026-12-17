package com.banduairlines.controller.checkin;

import java.util.List;

import com.banduairlines.dto.checkin.IdentificacionDto;
import org.springframework.web.bind.annotation.*;

import com.banduairlines.dto.checkin.ItinerarioDTO;
import com.banduairlines.service.checkin.CheckinItinerarioService;

@RestController
@RequestMapping("/api/v1/checkin")
public class CheckinItinerarioController {

    private final CheckinItinerarioService itinerarioReservaService;

    public CheckinItinerarioController(CheckinItinerarioService itinerarioReservaService) {
        this.itinerarioReservaService = itinerarioReservaService;
    }

    @PostMapping("/invitado/itinerario")
    public List<ItinerarioDTO> consultarItinerario(@RequestBody IdentificacionDto identificacion) {

        return itinerarioReservaService.consultarItinerario(identificacion.pnr(), identificacion.apellidos());
    }

    @GetMapping("/usuario/itinerario")
    public List<ItinerarioDTO> consultarItinerarioUsuario() {
        return itinerarioReservaService.consultarItinerarioUsuarioActual();
    }
}
