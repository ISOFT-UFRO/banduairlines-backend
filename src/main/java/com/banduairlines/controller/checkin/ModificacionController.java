package com.banduairlines.controller.checkin;

import com.banduairlines.dto.checkin.ModificacionDto;
import com.banduairlines.dto.checkin.ModificacionUsuarioDto;
import com.banduairlines.security.UsuarioActual;
import com.banduairlines.service.checkin.ModificacionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RequestMapping("/api/v1/checkin")
@RestController
public class ModificacionController {
    private final ModificacionService modificacionService;
    private final UsuarioActual usuarioActual;

    public ModificacionController(ModificacionService modificacionService, UsuarioActual usuarioActual) {
        this.modificacionService = modificacionService;
        this.usuarioActual = usuarioActual;
    }

    @PostMapping("/invitado/cambio/asiento")
    public ResponseEntity<Void> modificarAsientos(@Valid @RequestBody ModificacionDto modificacion) {
        modificacionService.modificarAsientos(modificacion);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/usuario/cambio/asiento")
    public ResponseEntity<Void> modificarAsientosUsuario(@Valid @RequestBody ModificacionUsuarioDto modificacion) {
        modificacionService.modificarAsientosUsuario(usuarioActual.exigirId(), modificacion);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
