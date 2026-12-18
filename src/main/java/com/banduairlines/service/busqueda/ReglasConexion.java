package com.banduairlines.service.busqueda;

import java.time.Duration;
import java.time.LocalDateTime;

/** Tiempo de espera permitido en el aeropuerto de escala de una conexión (RF-03). */
public final class ReglasConexion {

    public static final Duration ESPERA_MINIMA = Duration.ofMinutes(45);
    public static final Duration ESPERA_MAXIMA = Duration.ofHours(24);

    private ReglasConexion() {
    }

    /** true si entre la llegada del primer tramo y la salida del segundo hay entre 45 minutos y 24 horas. */
    public static boolean esEsperaValida(LocalDateTime llegadaPrimerTramo, LocalDateTime salidaSegundoTramo) {
        Duration espera = Duration.between(llegadaPrimerTramo, salidaSegundoTramo);
        return espera.compareTo(ESPERA_MINIMA) >= 0 && espera.compareTo(ESPERA_MAXIMA) <= 0;
    }
}
