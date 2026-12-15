package com.banduairlines.controller.admin;

import com.banduairlines.dto.admin.ActualizarAvionRequest;
import com.banduairlines.dto.admin.AvionRequest;
import com.banduairlines.dto.admin.AvionResponse;
import com.banduairlines.dto.admin.EstadoRequest;
import com.banduairlines.service.admin.AvionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/aeronaves")
@RequiredArgsConstructor
public class AvionController {

    private final AvionService avionService;

    @PostMapping
    public ResponseEntity<AvionResponse> crearAvion(
            @Valid @RequestBody AvionRequest request) {

        AvionResponse respuesta = avionService.crearAvion(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    @GetMapping("/{id}")
    public ResponseEntity<AvionResponse> obtenerAvion(
            @PathVariable Long id) {

        return ResponseEntity.ok(avionService.obtenerPorId(id));
    }

    @GetMapping
    public ResponseEntity<List<AvionResponse>> listarAviones() {
        return ResponseEntity.ok(avionService.listar());
    }

    @PutMapping("/{id}")
    public ResponseEntity<AvionResponse> actualizarAvion(
            @PathVariable Long id,
            @Valid @RequestBody ActualizarAvionRequest request) {

        return ResponseEntity.ok(avionService.actualizar(id, request));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<AvionResponse> cambiarEstado(
            @PathVariable Long id,
            @Valid @RequestBody EstadoRequest request) {

        return ResponseEntity.ok(avionService.cambiarEstado(id, request.activo()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarAvion(
            @PathVariable Long id) {

        avionService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}