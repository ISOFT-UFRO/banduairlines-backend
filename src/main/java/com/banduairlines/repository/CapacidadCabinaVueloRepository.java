package com.banduairlines.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.banduairlines.model.CapacidadCabinaVuelo;

public interface CapacidadCabinaVueloRepository extends JpaRepository<CapacidadCabinaVuelo, Long> {

    List<CapacidadCabinaVuelo> findByVueloId(Long vueloId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM CapacidadCabinaVuelo c WHERE c.vuelo.id = :vueloId")
    void eliminarPorVuelo(@Param("vueloId") Long vueloId);
}
