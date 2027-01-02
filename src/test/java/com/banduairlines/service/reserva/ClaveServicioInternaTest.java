package com.banduairlines.service.reserva;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.security.authentication.BadCredentialsException;

class ClaveServicioInternaTest {

    @Test
    void sinClavePropia_usaLaDePagos() {
        conPropiedades(Map.of("bandu.internas.service-key", "clave-pagos"), clave ->
                assertThatCode(() -> clave.exigir("clave-pagos")).doesNotThrowAnyException());
    }

    @Test
    void conClavePropia_tienePrioridad() {
        conPropiedades(Map.of("app.internal.service-key", "propia", "bandu.internas.service-key", "clave-pagos"), clave -> {
            assertThatCode(() -> clave.exigir("propia")).doesNotThrowAnyException();
            assertThatThrownBy(() -> clave.exigir("clave-pagos")).isInstanceOf(BadCredentialsException.class);
        });
    }

    @Test
    void sinNingunaClave_rechazaTodo() {
        conPropiedades(Map.of(), clave -> {
            assertThatThrownBy(() -> clave.exigir("")).isInstanceOf(BadCredentialsException.class);
            assertThatThrownBy(() -> clave.exigir(null)).isInstanceOf(BadCredentialsException.class);
        });
    }

    private static void conPropiedades(Map<String, Object> propiedades, Consumer<ClaveServicioInterna> prueba) {
        try (AnnotationConfigApplicationContext contexto = new AnnotationConfigApplicationContext()) {
            MutablePropertySources fuentes = contexto.getEnvironment().getPropertySources();
            // Sin las variables del equipo: si alguien ya definió la clave, no debe cambiar el resultado.
            fuentes.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
            fuentes.addFirst(new MapPropertySource("prueba", propiedades));
            contexto.register(ClaveServicioInterna.class);
            contexto.refresh();
            prueba.accept(contexto.getBean(ClaveServicioInterna.class));
        }
    }
}
