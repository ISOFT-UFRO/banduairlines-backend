package com.banduairlines.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.banduairlines.model.Avion;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AvionRepository extends JpaRepository<Avion, Long> {
        Optional<Avion> findByMatricula(String matricula);
        boolean existsByMatricula(String matricula);

        List<Avion> findAllByOrderByMatriculaAsc();

        @Query("""
                        select count(asiento)
                        from Asiento asiento
                        where asiento.aeronave.id = :aeronaveId
                        """)
        long contarAsientos(@Param("aeronaveId") Long aeronaveId);

        boolean existsByMatriculaAndIdNot(String matricula, Long id);

        @Query("""
                        select count(vuelo)
                        from Vuelo vuelo
                        where vuelo.aeronave.id = :aeronaveId
                          and vuelo.id not in (
                            select cerrado.vueloId from SeguimientoVuelo cerrado
                            where cerrado.estadoActual in (
                              com.banduairlines.model.enums.EstadoVuelo.ATERRIZADO,
                              com.banduairlines.model.enums.EstadoVuelo.CANCELADO))
                          and (vuelo.llegadaProgramada > :ahora
                            or vuelo.id in (select seguimiento.vueloId from SeguimientoVuelo seguimiento))
                        """)
        long contarVuelosPendientes(@Param("aeronaveId") Long aeronaveId, @Param("ahora") LocalDateTime ahora);

        @Query("""
                        select count(vuelo)
                        from Vuelo vuelo
                        where vuelo.aeronave.id = :aeronaveId
                        """)
        long contarVuelos(@Param("aeronaveId") Long aeronaveId);

        @Query("""
                        select count(boleto)
                        from Boleto boleto
                        where boleto.asientoId.aeronave.id = :aeronaveId
                        """)
        long contarBoletos(@Param("aeronaveId") Long aeronaveId);
    }
