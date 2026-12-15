package com.banduairlines.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.banduairlines.model.Avion;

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
    }
