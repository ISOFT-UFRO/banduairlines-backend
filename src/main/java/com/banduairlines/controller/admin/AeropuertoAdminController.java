package com.banduairlines.controller.admin;

import com.banduairlines.dto.admin.AeropuertoAdminRequest;
import com.banduairlines.dto.admin.AeropuertoAdminResponse;
import com.banduairlines.service.admin.AeropuertoAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/aeropuertos")
@RequiredArgsConstructor
public class AeropuertoAdminController {

    private final AeropuertoAdminService aeropuertoService;

    @GetMapping
    public ResponseEntity<List<AeropuertoAdminResponse>> listarAeropuertos() {
        return ResponseEntity.ok(aeropuertoService.listar());
    }

    @GetMapping("/{id}")
    public ResponseEntity<AeropuertoAdminResponse> obtenerAeropuerto(
            @PathVariable Long id) {

        return ResponseEntity.ok(aeropuertoService.obtenerPorId(id));
    }

    @PostMapping
    public ResponseEntity<AeropuertoAdminResponse> crearAeropuerto(
            @Valid @RequestBody AeropuertoAdminRequest request) {

        AeropuertoAdminResponse respuesta = aeropuertoService.crear(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    @PutMapping("/{id}")
    public ResponseEntity<AeropuertoAdminResponse> actualizarAeropuerto(
            @PathVariable Long id,
            @Valid @RequestBody AeropuertoAdminRequest request) {

        return ResponseEntity.ok(aeropuertoService.actualizar(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarAeropuerto(
            @PathVariable Long id) {

        aeropuertoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
