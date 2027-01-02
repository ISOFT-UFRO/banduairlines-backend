package com.banduairlines.service.reserva;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Component;

//endpoint 13
//Clave compartida entre módulos para las rutas /internas (cabecera X-Service-Key).
//Se lee de app.internal.service-key y, si no está, de bandu.internas.service-key, que es la que usa PAGOS para
//enviarla: así basta configurar una sola. Si no está ninguna de las dos, ninguna petición HTTP pasa.

@Component
public class ClaveServicioInterna {

    private final String clave;

    public ClaveServicioInterna(@Value("${app.internal.service-key:${bandu.internas.service-key:}}") String clave) {
        this.clave = clave;
    }

    // Lanza BadCredentialsException (401 NO_AUTENTICADO) si la contraseña falta o no coincide
    public void exigir(String claveRecibida) {
        boolean valida = !clave.isBlank()
                && claveRecibida != null
                && MessageDigest.isEqual(
                        clave.getBytes(StandardCharsets.UTF_8),
                        claveRecibida.getBytes(StandardCharsets.UTF_8));
        if (!valida) {
            throw new BadCredentialsException("Clave de servicio ausente o inválida");
        }
    }
}
