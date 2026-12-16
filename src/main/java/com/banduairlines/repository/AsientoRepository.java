package com.banduairlines.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.banduairlines.model.Asiento;
import com.banduairlines.model.enums.ClaseCabina;

public interface AsientoRepository extends JpaRepository<Asiento, Long> {

    List<Asiento> findByAeronaveId(Long aeronaveId);

    List<Asiento> findByAeronaveIdAndClaseCabina(Long aeronaveId, ClaseCabina claseCabina);

    @Query("""
            SELECT COUNT(a) FROM Asiento a
            WHERE a.aeronave.id = :aeronaveId
              AND a.claseCabina = :claseCabina
            """)
    long contarPorAeronaveYClaseCabina(
            @Param("aeronaveId") Long aeronaveId,
            @Param("claseCabina") ClaseCabina claseCabina
    );

    boolean existsByAeronaveIdAndFilaAndLetraAndIdNot(Long aeronaveId, Integer fila, String letra, Long id);

    @Query("""
            SELECT COUNT(b) FROM Boleto b
            WHERE b.asientoId.id = :asientoId
            """)
    long contarBoletos(@Param("asientoId") Long asientoId);

    @Query("""
            SELECT COUNT(v) FROM Vuelo v
            WHERE v.aeronave.id = :aeronaveId
              AND v.salidaProgramada > :ahora
              AND (SELECT COUNT(b) FROM Boleto b
                   WHERE b.vueloId.id = v.id
                     AND b.tarifaVueloId.claseCabina = :claseCabina
                     AND b.pasajeroId.tipo <> com.banduairlines.model.enums.TipoPasajero.BEBE
                     AND b.reserva.estado <> com.banduairlines.model.enums.EstadoReserva.CANCELADA)
                  >= (SELECT COUNT(a) FROM Asiento a
                      WHERE a.aeronave.id = :aeronaveId
                        AND a.claseCabina = :claseCabina)
            """)
    long contarVuelosSinCuposLibres(
            @Param("aeronaveId") Long aeronaveId,
            @Param("claseCabina") ClaseCabina claseCabina,
            @Param("ahora") LocalDateTime ahora
    );
}