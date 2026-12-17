package com.banduairlines.repository.checkin;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.banduairlines.model.CuponReembolso;

public interface CuponReembolsoRepository extends JpaRepository<CuponReembolso, Long> {

    List<CuponReembolso> findByReserva_IdOrderByIdAsc(Long reservaId);
}
