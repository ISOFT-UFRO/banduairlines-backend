package com.banduairlines.repository;

import com.banduairlines.model.Vuelo;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

// Lectura de Vuelo propia de Administración, para no modificar VueloRepository (Búsqueda):b
public interface VueloAdminRepository extends Repository<Vuelo, Long> {

    @EntityGraph(attributePaths = {"ruta.origen", "ruta.destino", "aeronave"})
    List<Vuelo> findAllByOrderBySalidaProgramadaDesc();

    @EntityGraph(attributePaths = {"ruta.origen", "ruta.destino", "aeronave"})
    Optional<Vuelo> findById(Long id);
}
