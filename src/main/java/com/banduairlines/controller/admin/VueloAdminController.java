package com.banduairlines.controller.admin;

import com.banduairlines.dto.busqueda.ProgramacionVueloResponse;
import com.banduairlines.service.admin.VueloAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/vuelos")
@RequiredArgsConstructor
public class VueloAdminController {

    private final VueloAdminService vueloService;

    @GetMapping
    public ResponseEntity<List<ProgramacionVueloResponse>> listarVuelos() {
        return ResponseEntity.ok(vueloService.listar());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProgramacionVueloResponse> obtenerVuelo(
            @PathVariable Long id) {

        return ResponseEntity.ok(vueloService.obtenerPorId(id));
    }
}
