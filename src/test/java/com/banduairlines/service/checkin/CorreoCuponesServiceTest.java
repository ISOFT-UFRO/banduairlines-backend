package com.banduairlines.service.checkin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.banduairlines.dto.checkin.CuponReembolsoResponse;

@ExtendWith(MockitoExtension.class)
class CorreoCuponesServiceTest {

    private static final String REMITENTE = "no-responder@banduairlines.local";
    private static final String DESTINATARIO = "pasajero@correo.cl";
    private static final String CODIGO = "ABC123";

    @Mock private JavaMailSender mailSender;

    private CorreoCuponesService service;
    private List<CuponReembolsoResponse> cupones;

    @BeforeEach
    void setUp() {
        service = new CorreoCuponesService(mailSender, REMITENTE);
        // 12:00 UTC = 09:00 en Santiago (UTC-3 en diciembre)
        OffsetDateTime hasta = OffsetDateTime.parse("2027-12-10T12:00:00Z");
        cupones = List.of(
                cupon("RBAAAAAAAAAA", "Matías", "Pérez", hasta),
                cupon("RBBBBBBBBBBB", "Sofía", "Pérez", hasta));
    }

    @AfterEach
    void limpiarTransaccion() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void sinTransaccion_enviaDeInmediatoConLosCuponesYLaHoraDeChile() {
        service.enviarTrasConfirmar(DESTINATARIO, CODIGO, cupones);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage mensaje = captor.getValue();
        assertThat(mensaje.getFrom()).isEqualTo(REMITENTE);
        assertThat(mensaje.getTo()).containsExactly(DESTINATARIO);
        assertThat(mensaje.getSubject()).contains(CODIGO);
        assertThat(mensaje.getText())
                .contains("RBAAAAAAAAAA: Matías Pérez")
                .contains("RBBBBBBBBBBB: Sofía Pérez")
                .contains("2 cupones de reembolso")
                .contains("10-12-2027 09:00 (hora de Chile)");
    }

    @Test
    void conTransaccion_enviaSoloDespuesDelCommit() {
        TransactionSynchronizationManager.initSynchronization();

        service.enviarTrasConfirmar(DESTINATARIO, CODIGO, cupones);

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void conTransaccionRevertida_noEnvia() {
        TransactionSynchronizationManager.initSynchronization();

        service.enviarTrasConfirmar(DESTINATARIO, CODIGO, cupones);
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void siElCorreoFalla_noLanzaError() {
        TransactionSynchronizationManager.initSynchronization();
        doThrow(new MailSendException("SMTP caído")).when(mailSender).send(any(SimpleMailMessage.class));

        service.enviarTrasConfirmar(DESTINATARIO, CODIGO, cupones);

        assertThatCode(() -> TransactionSynchronizationManager.getSynchronizations()
                .forEach(TransactionSynchronization::afterCommit))
                .doesNotThrowAnyException();
    }

    @Test
    void sinCuponesOSinDestinatario_noEnvia() {
        service.enviarTrasConfirmar(DESTINATARIO, CODIGO, List.of());
        service.enviarTrasConfirmar(null, CODIGO, cupones);
        service.enviarTrasConfirmar("  ", CODIGO, cupones);

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void unSoloCupon_usaSingular() {
        service.enviarTrasConfirmar(DESTINATARIO, CODIGO, cupones.subList(0, 1));

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getText()).contains("un cupón de reembolso");
    }

    private static CuponReembolsoResponse cupon(String codigo, String nombres, String apellidos, OffsetDateTime hasta) {
        return new CuponReembolsoResponse(codigo, 1L, nombres, apellidos, BigDecimal.valueOf(100),
                hasta.minusMonths(12), hasta, false);
    }
}
