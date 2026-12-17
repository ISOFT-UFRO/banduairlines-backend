package com.banduairlines.model;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * CHECK-IN (RF-05): cupón de reembolso entregado a un pasajero al cancelar una reserva confirmada.
 *
 * El cupón en sí es una {@link Promocion} (100 %, un solo uso) para que Reserva lo acepte en una compra nueva
 * sin cambios. Esta tabla registra a qué reserva y pasajero pertenece, y evita emitirlo dos veces.
 */
@Entity
@Table(name = "cupones_reembolso", uniqueConstraints = {
    @UniqueConstraint(name = "cupones_reembolso_reserva_id_pasajero_id_unique", columnNames = {"reserva_id", "pasajero_id"}),
    @UniqueConstraint(name = "cupones_reembolso_promocion_id_unique", columnNames = {"promocion_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CuponReembolso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reserva_id", nullable = false)
    private Reserva reserva;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pasajero_id", nullable = false)
    private Pasajero pasajero;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "promocion_id", nullable = false)
    private Promocion promocion;

    @CreationTimestamp
    @Column(name = "emitido_en", nullable = false, updatable = false)
    private LocalDateTime emitidoEn;
}
