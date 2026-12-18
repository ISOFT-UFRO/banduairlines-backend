package com.banduairlines.controller.checkin;

import com.banduairlines.dto.checkin.CheckinNoRegistradoDto;
import com.banduairlines.dto.checkin.CheckinRegistradoDTO;
import com.banduairlines.dto.checkin.IdentificacionDto;
import com.banduairlines.dto.checkin.PasajeroCheckinResponse;
import com.banduairlines.dto.checkin.PasajerosUsuarioDto;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.Vuelo;
import com.banduairlines.service.checkin.CheckinService;
import com.banduairlines.security.UsuarioActual;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;


@RequestMapping("/api/v1/checkin")
@RestController
public class CheckinController {
    private final CheckinService checkinService;
    private final UsuarioActual usuarioActual;

    public CheckinController(CheckinService checkinService, UsuarioActual usuarioActual) {
        this.checkinService = checkinService;
        this.usuarioActual = usuarioActual;
    }

    @PostMapping("/invitado/pasajeros")
    public List<PasajeroCheckinResponse> pasajerosNoRegistrado(@Valid @RequestBody IdentificacionDto identificacion) {
        Reserva reserva = checkinService.obtenerReserva(identificacion.pnr());
        if (reserva == null || !checkinService.verificarApellidos(reserva, identificacion.apellidos())) {
            throw new RecursoNoEncontradoException("No hay reservas registradas bajo estos datos");
        }
        return checkinService.listarPasajeros(reserva);
    }

    @PostMapping("/usuario/pasajeros")
    public List<PasajeroCheckinResponse> pasajerosRegistrado(@Valid @RequestBody PasajerosUsuarioDto peticion) {
        Reserva reserva = checkinService.obtenerReservaDeUsuario(peticion.pnr(), usuarioActual.exigirId());
        if (reserva == null) {
            throw new RecursoNoEncontradoException("No hay reservas registradas bajo estos datos");
        }
        return checkinService.listarPasajeros(reserva);
    }

    @PostMapping("/invitado/checkin")
    public ResponseEntity<?> checkinNoRegistrado(@RequestBody CheckinNoRegistradoDto cnr) {
        Reserva reserva = checkinService.obtenerReserva(cnr.pnr());
        if (reserva == null) {
            throw new RecursoNoEncontradoException("No hay reservas registradas bajo estos datos");
        }
        boolean valido = checkinService.verificarApellidos(reserva, cnr.apellidos());
        if (valido) {
            Vuelo vuelo = checkinService.buscarVueloEnPeriodoCheckin(reserva);
            if (vuelo==null){
                throw new ReglaNegocioException("Fuera del periodo de Check-In, intente más tarde");
            }
            checkinService.realizarCheckin(cnr.pasajeros(),reserva,vuelo);
            return new ResponseEntity<>(HttpStatus.CREATED);
        }
        throw new RecursoNoEncontradoException("No hay reservas registradas bajo estos datos");
    }

    @PostMapping("/usuario/checkin")
    public ResponseEntity<?> checkinRegistrado(@RequestBody CheckinRegistradoDTO cr) {
        Reserva reserva = checkinService.obtenerReservaDeUsuario(cr.pnr(), usuarioActual.exigirId());

        if (reserva == null) {
            throw new RecursoNoEncontradoException("No hay reservas registradas bajo estos datos");
        }

        Vuelo vuelo = checkinService.buscarVueloEnPeriodoCheckin(reserva);

        if (vuelo == null) {
            throw new ReglaNegocioException("Fuera del periodo de Check-In, intente más tarde");
        }

        checkinService.realizarCheckin(cr.pasajeros(), reserva, vuelo);

        return new ResponseEntity<>(HttpStatus.CREATED);
    }
}
