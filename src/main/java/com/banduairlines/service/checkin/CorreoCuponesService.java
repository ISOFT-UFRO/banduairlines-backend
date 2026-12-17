package com.banduairlines.service.checkin;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.banduairlines.dto.checkin.CuponReembolsoResponse;


@Service
public class CorreoCuponesService {

    private static final Logger log = LoggerFactory.getLogger(CorreoCuponesService.class);

    static final ZoneId ZONA_CORREO = ZoneId.of("America/Santiago");
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm", Locale.ROOT);

    private final JavaMailSender mailSender;
    private final String remitente;

    public CorreoCuponesService(JavaMailSender mailSender,
                                @Value("${app.mail.remitente}") String remitente) {
        this.mailSender = mailSender;
        this.remitente = remitente;
    }

    public void enviarTrasConfirmar(String destinatario, String codigoReserva, List<CuponReembolsoResponse> cupones) {
        if (destinatario == null || destinatario.isBlank() || cupones == null || cupones.isEmpty()) {
            return;
        }
        SimpleMailMessage mensaje = armarMensaje(destinatario.trim(), codigoReserva, cupones);

        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            enviar(mensaje, codigoReserva);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                enviar(mensaje, codigoReserva);
            }
        });
    }

    private void enviar(SimpleMailMessage mensaje, String codigoReserva) {
        try {
            mailSender.send(mensaje);
        } catch (RuntimeException ex) {
            log.warn("No se pudo enviar el correo con los cupones de la reserva {}", codigoReserva, ex);
        }
    }

    SimpleMailMessage armarMensaje(String destinatario, String codigoReserva, List<CuponReembolsoResponse> cupones) {
        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(destinatario);
        mensaje.setSubject("BanduAirlines - Cupones de reembolso de tu reserva " + codigoReserva);
        mensaje.setText(contenido(codigoReserva, cupones));
        return mensaje;
    }

    private static String contenido(String codigoReserva, List<CuponReembolsoResponse> cupones) {
        StringBuilder lineas = new StringBuilder();
        for (CuponReembolsoResponse cupon : cupones) {
            lineas.append("- ")
                    .append(cupon.codigoCupon())
                    .append(": ")
                    .append(nombreCompleto(cupon))
                    .append(", válido hasta el ")
                    .append(fechaChile(cupon.vigenteHasta()))
                    .append(" (hora de Chile)\n");
        }
        String cantidad = cupones.size() == 1
                ? "un cupón de reembolso"
                : cupones.size() + " cupones de reembolso, uno por pasajero";

        return """
                Hola:

                Tu reserva %s fue cancelada. Te entregamos %s:

                %s
                Cada cupón tiene un 100 %% de descuento y se puede usar una sola vez.
                Ingrésalo como código promocional al pagar una nueva reserva.

                También puedes ver tus cupones consultando tu reserva en BanduAirlines.

                Atentamente,
                Aerolineas BanduAirlines
                """.formatted(codigoReserva, cantidad, lineas);
    }

    private static String nombreCompleto(CuponReembolsoResponse cupon) {
        String nombres = cupon.nombres() != null ? cupon.nombres().trim() : "";
        String apellidos = cupon.apellidos() != null ? cupon.apellidos().trim() : "";
        return (nombres + " " + apellidos).trim();
    }

    private static String fechaChile(OffsetDateTime fecha) {
        return fecha != null ? fecha.atZoneSameInstant(ZONA_CORREO).format(FORMATO_FECHA) : "-";
    }
}
