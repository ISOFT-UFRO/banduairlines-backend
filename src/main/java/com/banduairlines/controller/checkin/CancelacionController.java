package com.banduairlines.controller.checkin;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.banduairlines.dto.checkin.CancelacionResponse;
import com.banduairlines.dto.checkin.CondicionesCancelacionResponse;
import com.banduairlines.dto.checkin.CredencialesReservaRequest;
import com.banduairlines.dto.checkin.CuponReembolsoResponse;
import com.banduairlines.exception.ApiError;
import com.banduairlines.exception.DemasiadosIntentosException;
import com.banduairlines.service.checkin.CancelacionService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;


@RestController
@RequestMapping("/api/v1/checkin")
public class CancelacionController {

    private final CancelacionService cancelacionService;

    public CancelacionController(CancelacionService cancelacionService) {
        this.cancelacionService = cancelacionService;
    }




    @GetMapping("/reservas/{codigo_reserva}/cancelacion")
    public CondicionesCancelacionResponse condicionesUsuario(@PathVariable("codigo_reserva") String codigoPnr) {
        return cancelacionService.condicionesUsuario(codigoPnr);
    }


    @PostMapping("/reservas/{codigo_reserva}/cancelacion")
    public CancelacionResponse cancelarUsuario(@PathVariable("codigo_reserva") String codigoPnr) {
        return cancelacionService.cancelarUsuario(codigoPnr);
    }


    @GetMapping("/reservas/{codigo_reserva}/cupones")
    public List<CuponReembolsoResponse> cuponesUsuario(@PathVariable("codigo_reserva") String codigoPnr) {
        return cancelacionService.cuponesUsuario(codigoPnr);
    }



    @PostMapping("/invitado/reservas/cancelacion/condiciones")
    public CondicionesCancelacionResponse condicionesInvitado(@Valid @RequestBody CredencialesReservaRequest request,
                                                              HttpServletRequest http) {
        return cancelacionService.condicionesInvitado(request, http.getRemoteAddr());
    }

    @PostMapping("/invitado/reservas/cancelacion")
    public CancelacionResponse cancelarInvitado(@Valid @RequestBody CredencialesReservaRequest request,
                                                HttpServletRequest http) {
        return cancelacionService.cancelarInvitado(request, http.getRemoteAddr());
    }

    @PostMapping("/invitado/reservas/cupones")
    public List<CuponReembolsoResponse> cuponesInvitado(@Valid @RequestBody CredencialesReservaRequest request,
                                                        HttpServletRequest http) {
        return cancelacionService.cuponesInvitado(request, http.getRemoteAddr());
    }


    // GlobalExceptionHandler no conoce DemasiadosIntentosException (la responderia 500), por eso se maneja aquí.
    @ExceptionHandler(DemasiadosIntentosException.class)
    public ResponseEntity<ApiError> demasiadosIntentos(DemasiadosIntentosException e, HttpServletRequest req) {
        HttpStatus estado = HttpStatus.TOO_MANY_REQUESTS;
        ApiError cuerpo = new ApiError(Instant.now(), estado.value(), estado.getReasonPhrase(),
                "DEMASIADOS_INTENTOS", e.getMessage(), req.getRequestURI(), List.of());
        return ResponseEntity.status(estado)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getReintentarEnSegundos()))
                .body(cuerpo);
    }
}
