package com.banduairlines.service.admin;

import com.banduairlines.dto.admin.ActualizarAvionRequest;
import com.banduairlines.dto.admin.AvionRequest;
import com.banduairlines.dto.admin.AvionResponse;

import java.util.List;

public interface AvionService {

    AvionResponse crearAvion(AvionRequest solicitud);

    AvionResponse obtenerPorId(Long id);

    List<AvionResponse> listar();

    AvionResponse actualizar(Long id, ActualizarAvionRequest solicitud);

    AvionResponse cambiarEstado(Long id, boolean activo);

    void eliminar(Long id);
}