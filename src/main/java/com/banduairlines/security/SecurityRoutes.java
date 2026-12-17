package com.banduairlines.security;

public final class SecurityRoutes {

        private SecurityRoutes() {
        }

        public static final String API = "/api/v1";

        public static final String[] PUBLICAS = {
                        API + "/health",
                        "/actuator/health",
                        "/actuator/health/**",
                        API + "/checkin/invitado/**",
                        API + "/busqueda/cotizar", // BÚSQUEDA: un invitado puede ver el desglose del precio
                        API + "/auth/**", // CUENTA: login y registro
                        API + "/pagos/notificaciones",
                        API + "/pagos/retorno",
                        API + "/pagos/reembolsos/notificaciones",
                        API + "/pagos/boletas/consulta",
                        API + "/internas/pagos",
                        API + "/internas/reservas/*/resultado-pago",
                        API + "/reservas/*/servicios",
                        API + "/reservas/*/promocion",
                        API + "/reservas/*/pago",
                        API + "/reservas/*/cancelacion",
                        API + "/reservas",
                        API + "/reservas/*/pasajeros",
                        API + "/reservas/*/contacto",
                        API + "/reservas/*/asientos"
        };

        public static final String[] PUBLICAS_GET = {
                        API + "/busqueda/**",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html",
                        API + "/reservas/*",
                        API + "/reservas/*/tramos/*/asientos",
                        API + "/pagos/*",
                        API + "/pagos/reservas/*/boleta",
                        API + "/pagos/boletas/*/pdf"
        };

        public static final String[] AUTH_PUBLICAS_POST = {
                        API + "/auth/registro",
                        API + "/auth/inicio-sesion",
                        API + "/auth/renovacion",
                        API + "/auth/recuperaciones"
        };

        public static final String[] AUTH_CODIGOS_RECUPERACION = {
                        API + "/auth/recuperaciones/*"
        };

        public static final String AUTH_CIERRE_SESION = API + "/auth/cierre-sesion";

        public static final String[] SOLO_PASAJERO = {
                        API + "/cuentas/actual/fidelizacion",
                        API + "/cuentas/actual/fidelizacion/**",
                        API + "/fidelizacion/**"
        };

        public static final String[] CUENTA_ACTUAL = {
                        API + "/cuentas/actual",
                        API + "/cuentas/actual/**"
        };

        public static final String[] SOLO_ADMIN = {
                        API + "/admin/**",
                        // BÚSQUEDA: programar y modificar vuelos (los GET de /busqueda/** siguen públicos)
                        API + "/busqueda/vuelos",
                        API + "/busqueda/vuelos/*"
        };

        public static final String[] PAGOS_API = {
                        API + "/internas/**",
                        API + "/pagos/**",
        };
}
