package com.banduairlines.service.admin;

import com.banduairlines.dto.admin.AeropuertoAdminRequest;
import com.banduairlines.dto.admin.AeropuertoAdminResponse;

import java.util.List;

public interface AeropuertoAdminService {

    List<AeropuertoAdminResponse> listar();

    AeropuertoAdminResponse obtenerPorId(Long id);

    AeropuertoAdminResponse crear(AeropuertoAdminRequest solicitud);

    AeropuertoAdminResponse actualizar(Long id, AeropuertoAdminRequest solicitud);

    void eliminar(Long id);
}
