package com.banduairlines.service.checkin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banduairlines.dto.checkin.CancelacionResponse;
import com.banduairlines.dto.checkin.CondicionesCancelacionResponse;
import com.banduairlines.dto.checkin.CredencialesReservaRequest;
import com.banduairlines.dto.checkin.PasajeroCancelacionResponse;
import com.banduairlines.dto.checkin.TramoCancelacionResponse;
import com.banduairlines.exception.ConflictoException;
import com.banduairlines.exception.DemasiadosIntentosException;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.Aeropuerto;
import com.banduairlines.model.Boleto;
import com.banduairlines.model.PackTarifario;
import com.banduairlines.model.Pasajero;
import com.banduairlines.model.Promocion;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.Ruta;
import com.banduairlines.model.TarifaVuelo;
import com.banduairlines.model.TarjetaEmbarque;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.CuponReembolso;
import com.banduairlines.model.enums.EstadoReserva;
import com.banduairlines.model.enums.TipoDescuento;
import com.banduairlines.model.enums.TipoPasajero;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.PromocionRepository;
import com.banduairlines.repository.ReservaRepository;
import com.banduairlines.repository.TarjetaEmbarqueRepository;
import com.banduairlines.repository.checkin.CuponReembolsoRepository;
import com.banduairlines.security.UsuarioActual;
import com.banduairlines.service.reserva.LimitadorIntentosBusqueda;

@ExtendWith(MockitoExtension.class)
class CancelacionServiceTest {

    // 12:00 UTC = 09:00 en Santiago (UTC-3 en diciembre)
    private static final Instant AHORA = Instant.parse("2026-12-10T12:00:00Z");
    private static final ZoneId SANTIAGO = ZoneId.of("America/Santiago");
    private static final ZoneId PASCUA = ZoneId.of("Pacific/Easter");
    private static final String CODIGO = "ABC123";
    private static final String CORREO = "pasajero@correo.cl";
    private static final long USUARIO_ID = 7L;

    @Mock private ReservaRepository reservaRepository;
    @Mock private BoletoRepository boletoRepository;
    @Mock private TarjetaEmbarqueRepository tarjetaEmbarqueRepository;
    @Mock private PromocionRepository promocionRepository;
    @Mock private CuponReembolsoRepository cuponReembolsoRepository;
    @Mock private UsuarioActual usuarioActual;
    @Mock private CorreoCuponesService correoCupones;

    private CancelacionService service;
    private Reserva reserva;
    private Pasajero adulto;
    private Pasajero nino;
    private List<Boleto> boletos;
    private List<TarjetaEmbarque> tarjetas;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(AHORA, ZoneOffset.UTC);
        service = new CancelacionService(reservaRepository, boletoRepository, tarjetaEmbarqueRepository,
                promocionRepository, cuponReembolsoRepository, usuarioActual, new LimitadorIntentosBusqueda(),
                correoCupones, clock, 12);

        reserva = Reserva.builder()
                .id(1L)
                .codigoReserva(CODIGO)
                .emailContacto(CORREO)
                .estado(EstadoReserva.CONFIRMADA)
                .subtotal(BigDecimal.valueOf(100000))
                .descuento(BigDecimal.ZERO)
                .total(BigDecimal.valueOf(100000))
                .build();
        adulto = pasajero(10L, "Matías", TipoPasajero.ADULTO);
        nino = pasajero(11L, "Sofía", TipoPasajero.NINO);
        Vuelo ida = vuelo(1L, enSantiago(Duration.ofHours(30)));
        boletos = new ArrayList<>(List.of(
                boleto(100L, adulto, ida, 50000),
                boleto(101L, nino, ida, 50000)));
        tarjetas = new ArrayList<>();

        lenient().when(reservaRepository.findByCodigoReservaAndUsuario_Id(CODIGO, USUARIO_ID)).thenReturn(Optional.of(reserva));
        lenient().when(reservaRepository.findByCodigoReserva(CODIGO)).thenReturn(Optional.of(reserva));
        lenient().when(reservaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(reserva));
        lenient().when(usuarioActual.exigirId()).thenReturn(USUARIO_ID);
        lenient().when(boletoRepository.findByReserva_IdOrderByOrdenTramoAscIdAsc(1L)).thenAnswer(i -> boletos);
        lenient().when(tarjetaEmbarqueRepository.findByBoletoReserva(reserva)).thenAnswer(i -> tarjetas);
        lenient().when(promocionRepository.existsByCodigo(anyString())).thenReturn(false);
        lenient().when(promocionRepository.save(any(Promocion.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(cuponReembolsoRepository.save(any(CuponReembolso.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void cancelar_confirmadaEnPlazo_cancelaYEntregaUnCuponPorPasajero() {
        CancelacionResponse r = service.cancelarUsuario(CODIGO);

        assertThat(reserva.getEstado()).isEqualTo(EstadoReserva.CANCELADA);
        assertThat(r.estadoReserva()).isEqualTo("CANCELADA");
        assertThat(r.canceladaEn()).isEqualTo(AHORA.atOffset(ZoneOffset.UTC));
        assertThat(r.cupones()).hasSize(2);
        assertThat(r.cupones()).extracting(c -> c.pasajeroId()).containsExactly(10L, 11L);
        assertThat(r.pasajeros()).allMatch(PasajeroCancelacionResponse::recibeCupon);
        verify(reservaRepository).save(reserva);

        ArgumentCaptor<Promocion> promociones = ArgumentCaptor.forClass(Promocion.class);
        verify(promocionRepository, times(2)).save(promociones.capture());
        Promocion cupon = promociones.getValue();
        LocalDateTime ahoraUtc = LocalDateTime.ofInstant(AHORA, ZoneOffset.UTC);
        assertThat(cupon.getTipoDescuento()).isEqualTo(TipoDescuento.PORCENTAJE);
        assertThat(cupon.getValor()).isEqualByComparingTo("100");
        assertThat(cupon.getUsosMaximos()).isEqualTo(1);
        assertThat(cupon.getActiva()).isTrue();
        assertThat(cupon.getCodigo()).startsWith("RB").hasSize(12);
        assertThat(cupon.getVigenteDesde()).isEqualTo(ahoraUtc);
        assertThat(cupon.getVigenteHasta()).isEqualTo(ahoraUtc.plusMonths(12));

        verify(correoCupones).enviarTrasConfirmar(CORREO, CODIGO, r.cupones());
    }

    @Test
    void cancelar_sinCuponesPorCheckin_noEnviaCorreo() {
        tarjetas.add(TarjetaEmbarque.builder().boleto(boletos.get(0)).codigoEmbarque("TE0000000001").build());
        tarjetas.add(TarjetaEmbarque.builder().boleto(boletos.get(1)).codigoEmbarque("TE0000000002").build());

        CancelacionResponse r = service.cancelarUsuario(CODIGO);

        assertThat(reserva.getEstado()).isEqualTo(EstadoReserva.CANCELADA);
        assertThat(r.cupones()).isEmpty();
        verify(correoCupones, never()).enviarTrasConfirmar(any(), any(), any());
    }

    @Test
    void cancelar_conMuchaAnticipacion_tambienEntregaCupones() {
        boletos.forEach(b -> b.getVueloId().setSalidaProgramada(enSantiago(Duration.ofDays(20))));

        CancelacionResponse r = service.cancelarUsuario(CODIGO);

        assertThat(r.cupones()).hasSize(2);
    }

    @Test
    void cancelar_justoUnaHoraAntes_entregaCupones() {
        boletos.forEach(b -> b.getVueloId().setSalidaProgramada(enSantiago(Duration.ofHours(1))));

        assertThat(service.cancelarUsuario(CODIGO).cupones()).hasSize(2);
    }

    @Test
    void cancelar_enLaUltimaHora_lanzaFueraDePlazoYNoCancela() {
        boletos.forEach(b -> b.getVueloId().setSalidaProgramada(enSantiago(Duration.ofMinutes(30))));

        assertThatThrownBy(() -> service.cancelarUsuario(CODIGO))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo(CancelacionService.FUERA_DE_PLAZO));
        assertThat(reserva.getEstado()).isEqualTo(EstadoReserva.CONFIRMADA);
        verify(reservaRepository, never()).save(any());
        verify(promocionRepository, never()).save(any());
        verify(correoCupones, never()).enviarTrasConfirmar(any(), any(), any());
    }

    @Test
    void cancelar_unMinutoDespuesDelLimite_lanzaFueraDePlazo() {
        boletos.forEach(b -> b.getVueloId().setSalidaProgramada(enSantiago(Duration.ofMinutes(59))));

        assertThatThrownBy(() -> service.cancelarUsuario(CODIGO))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo(CancelacionService.FUERA_DE_PLAZO));
    }

    @Test
    void condiciones_enLaUltimaHora_noEsCancelable() {
        boletos.forEach(b -> b.getVueloId().setSalidaProgramada(enSantiago(Duration.ofMinutes(30))));

        CondicionesCancelacionResponse c = service.condicionesUsuario(CODIGO);

        assertThat(c.cancelable()).isFalse();
        assertThat(c.motivo()).isEqualTo(CancelacionService.FUERA_DE_PLAZO);
        assertThat(c.cuponesAEmitir()).isZero();
        assertThat(c.pasajeros()).extracting(PasajeroCancelacionResponse::motivo)
                .containsOnly(CancelacionService.FUERA_DE_PLAZO);
    }

    @Test
    void cancelar_salidaEnHoraLocal_seComparaConLaHoraDeSantiagoYNoConUtc() {
        // 12:30 en Santiago = 15:30 UTC: faltan 3,5 horas. Comparado contra 12:00 UTC parecerian 30 minutos.
        boletos.forEach(b -> b.getVueloId().setSalidaProgramada(LocalDateTime.of(2026, 12, 10, 12, 30)));

        CancelacionResponse r = service.cancelarUsuario(CODIGO);

        assertThat(r.cupones()).hasSize(2);
    }

    @Test
    void cancelar_vueloDesdeIslaDePascua_usaLaZonaDeSuAeropuerto() {
        // 08:30 en Isla de Pascua (UTC-5) = 13:30 UTC: faltan 1,5 horas. Con la hora de Santiago ya habria salido.
        Vuelo desdePascua = vuelo(3L, LocalDateTime.of(2026, 12, 10, 8, 30), aeropuerto("IPC", "Isla de Pascua", PASCUA));
        boletos.forEach(b -> b.setVueloId(desdePascua));

        CondicionesCancelacionResponse c = service.condicionesUsuario(CODIGO);

        assertThat(c.cancelable()).isTrue();
        assertThat(c.cuponesAEmitir()).isEqualTo(2);
        assertThat(c.salidaPrimerTramo().getOffset()).isEqualTo(ZoneOffset.ofHours(-5));
        assertThat(c.salidaPrimerTramo().toInstant()).isEqualTo(Instant.parse("2026-12-10T13:30:00Z"));
    }

    @Test
    void cancelar_pasajeroConCheckin_noRecibeCuponPeroLosDemasSi() {
        tarjetas.add(TarjetaEmbarque.builder().boleto(boletos.get(0)).codigoEmbarque("TE0000000001").build());

        CancelacionResponse r = service.cancelarUsuario(CODIGO);

        assertThat(reserva.getEstado()).isEqualTo(EstadoReserva.CANCELADA);
        assertThat(r.cupones()).extracting(c -> c.pasajeroId()).containsExactly(11L);
        assertThat(r.pasajeros().get(0).recibeCupon()).isFalse();
        assertThat(r.pasajeros().get(0).motivo()).isEqualTo(CancelacionService.MOTIVO_CHECKIN_REALIZADO);
    }

    @Test
    void cancelar_pasajeroSinCobro_noRecibeCupon() {
        boletos.get(1).setPrecioTarifa(BigDecimal.ZERO);

        CancelacionResponse r = service.cancelarUsuario(CODIGO);

        assertThat(r.cupones()).extracting(c -> c.pasajeroId()).containsExactly(10L);
        assertThat(r.pasajeros().get(1).motivo()).isEqualTo(CancelacionService.MOTIVO_SIN_COBRO);
    }

    @Test
    void cancelar_idaYVuelta_unSoloCuponPorPasajero() {
        Vuelo vuelta = vuelo(2L, enSantiago(Duration.ofDays(5)));
        boletos.add(boleto(102L, adulto, vuelta, 40000));
        boletos.add(boleto(103L, nino, vuelta, 40000));

        assertThat(service.cancelarUsuario(CODIGO).cupones()).hasSize(2);
    }

    @Test
    void cancelar_primerVueloYaSalio_lanzaVueloYaSalio() {
        boletos.forEach(b -> b.getVueloId().setSalidaProgramada(enSantiago(Duration.ofMinutes(-5))));

        assertThatThrownBy(() -> service.cancelarUsuario(CODIGO))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo(CancelacionService.VUELO_YA_SALIO));
        assertThat(reserva.getEstado()).isEqualTo(EstadoReserva.CONFIRMADA);
        verify(reservaRepository, never()).save(any());
    }

    @Test
    void cancelar_yaCancelada_lanzaConflicto() {
        reserva.setEstado(EstadoReserva.CANCELADA);

        assertThatThrownBy(() -> service.cancelarUsuario(CODIGO))
                .isInstanceOfSatisfying(ConflictoException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo(CancelacionService.RESERVA_YA_CANCELADA));
        verify(promocionRepository, never()).save(any());
    }

    @Test
    void cancelar_pendientePago_lanzaConflicto() {
        reserva.setEstado(EstadoReserva.PENDIENTE_PAGO);

        assertThatThrownBy(() -> service.cancelarUsuario(CODIGO))
                .isInstanceOfSatisfying(ConflictoException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo(CancelacionService.RESERVA_NO_CONFIRMADA));
    }

    @Test
    void cancelar_sinCodigoDeCuponDisponible_lanzaEmisionCupones() {
        when(promocionRepository.existsByCodigo(anyString())).thenReturn(true);

        assertThatThrownBy(() -> service.cancelarUsuario(CODIGO))
                .isInstanceOfSatisfying(ConflictoException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo(CancelacionService.EMISION_CUPONES));
        verify(promocionRepository, never()).save(any());
        verify(correoCupones, never()).enviarTrasConfirmar(any(), any(), any());
    }

    @Test
    void cancelar_reservaDeOtroUsuario_noSeEncuentra() {
        when(usuarioActual.exigirId()).thenReturn(99L);

        assertThatThrownBy(() -> service.cancelarUsuario(CODIGO))
                .isInstanceOfSatisfying(RecursoNoEncontradoException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo(CancelacionService.RESERVA_NO_ENCONTRADA));
    }

    @Test
    void invitado_codigoYCorreoSinImportarMayusculas_cancela() {
        CancelacionResponse r = service.cancelarInvitado(
                new CredencialesReservaRequest("  Pasajero@Correo.CL ", "abc123"), "10.0.0.1");

        assertThat(r.estadoReserva()).isEqualTo("CANCELADA");
        assertThat(r.cupones()).hasSize(2);
    }

    @Test
    void invitado_correoQueNoCoincide_noSeEncuentra() {
        assertThatThrownBy(() -> service.cancelarInvitado(
                new CredencialesReservaRequest("otro@correo.cl", CODIGO), "10.0.0.1"))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThat(reserva.getEstado()).isEqualTo(EstadoReserva.CONFIRMADA);
    }

    @Test
    void invitado_demasiadosFallos_lanzaDemasiadosIntentos() {
        CredencialesReservaRequest malas = new CredencialesReservaRequest("otro@correo.cl", CODIGO);
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> service.condicionesInvitado(malas, "10.0.0.1"))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }

        assertThatThrownBy(() -> service.cancelarInvitado(malas, "10.0.0.1"))
                .isInstanceOf(DemasiadosIntentosException.class);
        assertThat(reserva.getEstado()).isEqualTo(EstadoReserva.CONFIRMADA);
    }

    @Test
    void condiciones_noModificanLaReserva() {
        tarjetas.add(TarjetaEmbarque.builder().boleto(boletos.get(1)).codigoEmbarque("TE0000000002").build());

        CondicionesCancelacionResponse c = service.condicionesUsuario(CODIGO);

        assertThat(c.cancelable()).isTrue();
        assertThat(c.motivo()).isNull();
        assertThat(c.cuponesAEmitir()).isEqualTo(1);
        assertThat(c.limiteCupones()).isEqualTo(AHORA.plus(Duration.ofHours(29)).atZone(SANTIAGO).toOffsetDateTime());
        assertThat(c.limiteCupones().getOffset()).isEqualTo(ZoneOffset.ofHours(-3));
        assertThat(reserva.getEstado()).isEqualTo(EstadoReserva.CONFIRMADA);
        verify(reservaRepository, never()).save(any());
        verify(promocionRepository, never()).save(any());
    }

    @Test
    void condiciones_incluyenTramosPackYCorreo() {
        Vuelo vuelta = vuelo(2L, enSantiago(Duration.ofDays(5)));
        boletos.add(boleto(102L, adulto, vuelta, 40000));
        boletos.add(boleto(103L, nino, vuelta, 40000));

        CondicionesCancelacionResponse c = service.condicionesUsuario(CODIGO);

        assertThat(c.correoContacto()).isEqualTo(CORREO);
        assertThat(c.tramos()).extracting(TramoCancelacionResponse::codigoVuelo).containsExactly("BA1", "BA2");
        TramoCancelacionResponse ida = c.tramos().get(0);
        assertThat(ida.origenIata()).isEqualTo("SCL");
        assertThat(ida.origenCiudad()).isEqualTo("Santiago");
        assertThat(ida.destinoIata()).isEqualTo("PMC");
        assertThat(ida.destinoCiudad()).isEqualTo("Puerto Montt");
        assertThat(ida.pack()).isEqualTo("Light");
        assertThat(ida.salidaProgramada().getOffset()).isEqualTo(ZoneOffset.ofHours(-3));
        assertThat(ida.llegadaProgramada().toInstant())
                .isEqualTo(ida.salidaProgramada().toInstant().plus(Duration.ofHours(2)));
    }

    @Test
    void condiciones_reservaCancelada_noEsCancelable() {
        reserva.setEstado(EstadoReserva.CANCELADA);

        CondicionesCancelacionResponse c = service.condicionesUsuario(CODIGO);

        assertThat(c.cancelable()).isFalse();
        assertThat(c.motivo()).isEqualTo(CancelacionService.RESERVA_YA_CANCELADA);
        assertThat(c.cuponesAEmitir()).isZero();
    }

    // ---------------------------------------------------------------- Fixtures

    /** Hora local de Santiago que corresponde a AHORA + desdeAhora. */
    private static LocalDateTime enSantiago(Duration desdeAhora) {
        return AHORA.plus(desdeAhora).atZone(SANTIAGO).toLocalDateTime();
    }

    private static Aeropuerto aeropuerto(String iata, String ciudad, ZoneId zona) {
        return Aeropuerto.builder().codigoIata(iata).ciudad(ciudad).zonaHoraria(zona.getId()).build();
    }

    private static Pasajero pasajero(Long id, String nombre, TipoPasajero tipo) {
        return Pasajero.builder().id(id).nombre(nombre).apellido("Pérez").tipo(tipo).build();
    }

    private static Vuelo vuelo(Long id, LocalDateTime salida) {
        return vuelo(id, salida, aeropuerto("SCL", "Santiago", SANTIAGO));
    }

    private static Vuelo vuelo(Long id, LocalDateTime salida, Aeropuerto origen) {
        Ruta ruta = Ruta.builder()
                .origen(origen)
                .destino(aeropuerto("PMC", "Puerto Montt", SANTIAGO))
                .build();
        return Vuelo.builder()
                .id(id)
                .codigoVuelo("BA" + id)
                .ruta(ruta)
                .salidaProgramada(salida)
                .llegadaProgramada(salida.plusHours(2))
                .build();
    }

    private Boleto boleto(Long id, Pasajero pasajero, Vuelo vuelo, long precio) {
        TarifaVuelo tarifa = TarifaVuelo.builder()
                .pack(PackTarifario.builder().nombre("Light").build())
                .build();
        return Boleto.builder()
                .id(id)
                .reserva(reserva)
                .pasajeroId(pasajero)
                .vueloId(vuelo)
                .tarifaVueloId(tarifa)
                .precioTarifa(BigDecimal.valueOf(precio))
                .build();
    }
}
