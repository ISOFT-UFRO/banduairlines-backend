package com.banduairlines.repository;

import com.banduairlines.model.Aeropuerto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

// Consultas propias de Administración, para no modificar AeropuertoRepository (compartido) :b
public interface AeropuertoAdminRepository extends JpaRepository<Aeropuerto, Long> {

    List<Aeropuerto> findAllByOrderByCiudadAscCodigoIataAsc();

    boolean existsByCodigoIata(String codigoIata);

    @Query("""
            select count(ruta)
            from Ruta ruta
            where ruta.origen.id = :aeropuertoId
               or ruta.destino.id = :aeropuertoId
            """)
    long contarRutas(@Param("aeropuertoId") Long aeropuertoId);
}
