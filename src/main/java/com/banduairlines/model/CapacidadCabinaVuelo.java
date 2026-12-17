package com.banduairlines.model;

import jakarta.persistence.*;
import lombok.*;

import com.banduairlines.model.enums.ClaseCabina;

/** Capacidad de una clase de cabina configurada para un vuelo puntual (RF-10). */
@Entity
@Table(name = "capacidades_cabina_vuelo", uniqueConstraints = {
    @UniqueConstraint(name = "capacidades_cabina_vuelo_vuelo_id_clase_cabina_unique", columnNames = {"vuelo_id", "clase_cabina"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CapacidadCabinaVuelo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vuelo_id", nullable = false)
    private Vuelo vuelo;

    @Enumerated(EnumType.STRING)
    @Column(name = "clase_cabina", nullable = false)
    private ClaseCabina claseCabina;

    @Column(nullable = false)
    private Integer capacidad;
}
