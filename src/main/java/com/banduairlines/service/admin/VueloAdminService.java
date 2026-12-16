package com.banduairlines.service.admin;

import com.banduairlines.dto.busqueda.ProgramacionVueloResponse;

import java.util.List;

public interface VueloAdminService {

    List<ProgramacionVueloResponse> listar();

    ProgramacionVueloResponse obtenerPorId(Long id);
}
