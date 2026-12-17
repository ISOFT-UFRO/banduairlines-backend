package com.banduairlines.service.checkin;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.banduairlines.dto.checkin.CancelacionResponse;
import com.banduairlines.dto.checkin.CondicionesCancelacionResponse;
import com.banduairlines.dto.checkin.CredencialesReservaRequest;
import com.banduairlines.dto.checkin.CuponReembolsoResponse;
import com.banduairlines.dto.checkin.PasajeroCancelacionResponse;
import com.banduairlines.dto.checkin.TramoCancelacionResponse;
import com.banduairlines.exception.ConflictoException;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.Aeropuerto;
import com.banduairlines.model.Boleto;
import com.banduairlines.model.BoletoExtra;
import com.banduairlines.model.Pasajero;
import com.banduairlines.model.Promocion;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.CuponReembolso;
import com.banduairlines.model.enums.EstadoReserva;
import com.banduairlines.model.enums.TipoDescuento;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.PromocionRepository;
import com.banduairlines.repository.ReservaRepository;
import com.banduairlines.repository.TarjetaEmbarqueRepository;
import com.banduairlines.repository.checkin.CuponReembolsoRepository;
import com.banduairlines.security.UsuarioActual;
import com.banduairlines.service.reserva.LimitadorIntentosBusqueda;

@Service
public class CancelacionService {

    static final String RESERVA_NO_ENCONTRADA = "RESERVA_NO_ENCONTRADA";
    static final String RESERVA_YA_CANCELADA = "RESERVA_YA_CANCELADA";
    static final String RESERVA_NO_CONFIRMADA = "RESERVA_NO_CONFIRMADA";
    static final String RESERVA_SIN_VUELOS = "RESERVA_SIN_VUELOS";
    static final String VUELO_YA_SALIO = "VUELO_YA_SALIO";
    static final String FUERA_DE_PLAZO = "FUERA_DE_PLAZO";
    static final String EMISION_CUPONES = "EMISION_CUPONES";


    static final String MOTIVO_CHECKIN_REALIZADO = "CHECKIN_REALIZADO";
    static final String MOTIVO_SIN_COBRO = "SIN_COBRO";

    static final Duration ANTICIPACION_CUPON = Duration.ofHours(1);
    static final BigDecimal PORCENTAJE_CUPON = BigDecimal.valueOf(100);
    static final String PREFIJO_CUPON = "RB";
    static final ZoneId ZONA_POR_DEFECTO = ZoneId.of("America/Santiago");
    private static final String ALFABETO_CUPON = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // sin O/0 ni I/1
    private static final int LARGO_SUFIJO_CUPON = 10;
    private static final int INTENTOS_CODIGO = 5;

    private final ReservaRepository reservaRepository;
    private final BoletoRepository boletoRepository;
    private final TarjetaEmbarqueRepository tarjetaEmbarqueRepository;
    private final PromocionRepository promocionRepository;
    private final CuponReembolsoRepository cuponReembolsoRepository;
    private final UsuarioActual usuarioActual;
    private final LimitadorIntentosBusqueda limitador;
    private final CorreoCuponesService correoCupones;
    private final Clock clock;
    private final long vigenciaMesesCupon;
    private final SecureRandom random = new SecureRandom();

    public CancelacionService(ReservaRepository reservaRepository,
                              BoletoRepository boletoRepository,
                              TarjetaEmbarqueRepository tarjetaEmbarqueRepository,
                              PromocionRepository promocionRepository,
                              CuponReembolsoRepository cuponReembolsoRepository,
                              UsuarioActual usuarioActual,
                              LimitadorIntentosBusqueda limitador,
                              CorreoCuponesService correoCupones,
                              Clock clock,

                              @Value("${app.checkin.cupon.vigencia-meses:12}") long vigenciaMesesCupon) {
        this.reservaRepository = reservaRepository;
        this.boletoRepository = boletoRepository;
        this.tarjetaEmbarqueRepository = tarjetaEmbarqueRepository;
        this.promocionRepository = promocionRepository;
        this.cuponReembolsoRepository = cuponReembolsoRepository;
        this.usuarioActual = usuarioActual;
        this.limitador = limitador;
        this.correoCupones = correoCupones;
        this.clock = clock;
        this.vigenciaMesesCupon = vigenciaMesesCupon;
    }



    @Transactional(readOnly = true)
    public CondicionesCancelacionResponse condicionesUsuario(String codigoPnr) {
        return aCondiciones(evaluar(reservaDeUsuario(codigoPnr)));
    }

    @Transactional
    public CancelacionResponse cancelarUsuario(String codigoPnr) {
        return cancelar(reservaDeUsuario(codigoPnr));
    }

    @Transactional(readOnly = true)
    public List<CuponReembolsoResponse> cuponesUsuario(String codigoPnr) {
        return cupones(reservaDeUsuario(codigoPnr));
    }



    @Transactional(readOnly = true)
    public CondicionesCancelacionResponse condicionesInvitado(CredencialesReservaRequest credenciales, String ip) {
        return aCondiciones(evaluar(reservaDeInvitado(credenciales, ip)));
    }

    @Transactional
    public CancelacionResponse cancelarInvitado(CredencialesReservaRequest credenciales, String ip) {
        return cancelar(reservaDeInvitado(credenciales, ip));
    }

    @Transactional(readOnly = true)
    public List<CuponReembolsoResponse> cuponesInvitado(CredencialesReservaRequest credenciales, String ip) {
        return cupones(reservaDeInvitado(credenciales, ip));
    }



    private Reserva reservaDeUsuario(String codigoPnr) {
        Long usuarioId = usuarioActual.exigirId();
        return reservaRepository.findByCodigoReservaAndUsuario_Id(normalizarCodigo(codigoPnr), usuarioId)
                .orElseThrow(this::reservaNoEncontrada);
    }

    private Reserva reservaDeInvitado(CredencialesReservaRequest credenciales, String ip) {
        String clienteIp = ip == null ? "desconocida" : ip;
        String codigo = normalizarCodigo(credenciales.codigoPnr());
        String correo = credenciales.correoElectronico().trim().toLowerCase(Locale.ROOT);

        limitador.exigirCupo(clienteIp, codigo, correo);
        limitador.registrarIntento(clienteIp);

        return reservaRepository.findByCodigoReserva(codigo)
                .filter(r -> r.getEmailContacto() != null && r.getEmailContacto().trim().equalsIgnoreCase(correo))
                .orElseThrow(() -> {
                    limitador.registrarFallo(codigo, correo);
                    return reservaNoEncontrada();
                });
    }

    private static String normalizarCodigo(String codigoPnr) {
        return codigoPnr == null ? "" : codigoPnr.trim().toUpperCase(Locale.ROOT);
    }

    private RecursoNoEncontradoException reservaNoEncontrada() {
        return new RecursoNoEncontradoException("No se encontró una reserva con los datos indicados")
                .conCodigo(RESERVA_NO_ENCONTRADA);
    }



    private CancelacionResponse cancelar(Reserva encontrada) {

        Reserva reserva = reservaRepository.findByIdForUpdate(encontrada.getId())
                .orElseThrow(this::reservaNoEncontrada);

        Evaluacion evaluacion = evaluar(reserva);
        if (evaluacion.motivoNoCancelable() != null) {
            throw excepcionNoCancelable(evaluacion.motivoNoCancelable());
        }

        reserva.setEstado(EstadoReserva.CANCELADA);
        reservaRepository.save(reserva);

        LocalDateTime ahoraUtc = LocalDateTime.ofInstant(evaluacion.ahora(), ZoneOffset.UTC);
        List<CuponReembolsoResponse> cupones = new ArrayList<>();
        for (Pasajero pasajero : evaluacion.pasajerosConCupon()) {
            Promocion promocion = promocionRepository.save(nuevoCupon(ahoraUtc));
            CuponReembolso cupon = cuponReembolsoRepository.save(CuponReembolso.builder()
                    .reserva(reserva)
                    .pasajero(pasajero)
                    .promocion(promocion)
                    .build());
            cupones.add(aCuponResponse(cupon));
        }

        if (!cupones.isEmpty()) {
            correoCupones.enviarTrasConfirmar(reserva.getEmailContacto(), reserva.getCodigoReserva(), cupones);
        }

        return new CancelacionResponse(
                reserva.getCodigoReserva(),
                reserva.getEstado().name(),
                evaluacion.ahora().atOffset(ZoneOffset.UTC),
                cupones,
                evaluacion.pasajeros());
    }

    private List<CuponReembolsoResponse> cupones(Reserva reserva) {
        return cuponReembolsoRepository.findByReserva_IdOrderByIdAsc(reserva.getId()).stream()
                .map(this::aCuponResponse)
                .toList();
    }


    private record Evaluacion(
            Reserva reserva,
            Instant ahora,
            List<Boleto> boletos,
            ZonedDateTime salidaPrimerTramo,
            ZonedDateTime limiteCupones,
            String motivoNoCancelable,
            List<Pasajero> pasajerosConCupon,
            List<PasajeroCancelacionResponse> pasajeros) {
    }

    private Evaluacion evaluar(Reserva reserva) {
        Instant ahora = clock.instant();
        List<Boleto> boletos = boletoRepository.findByReserva_IdOrderByOrdenTramoAscIdAsc(reserva.getId());

        ZonedDateTime salidaPrimerTramo = boletos.stream()
                .map(b -> salidaLocal(b.getVueloId()))
                .filter(s -> s != null)
                .min(Comparator.comparing(ZonedDateTime::toInstant))
                .orElse(null);
        ZonedDateTime limiteCupones = salidaPrimerTramo != null ? salidaPrimerTramo.minus(ANTICIPACION_CUPON) : null;

        String motivoNoCancelable = motivoNoCancelable(reserva, salidaPrimerTramo, limiteCupones, ahora);

        Set<Long> pasajerosConCheckin = tarjetaEmbarqueRepository.findByBoletoReserva(reserva).stream()
                .map(t -> t.getBoleto().getPasajeroId().getId())
                .collect(Collectors.toSet());


        Map<Long, List<Boleto>> boletosPorPasajero = new LinkedHashMap<>();
        Map<Long, Pasajero> pasajerosPorId = new LinkedHashMap<>();
        for (Boleto boleto : boletos) {
            Pasajero pasajero = boleto.getPasajeroId();
            pasajerosPorId.putIfAbsent(pasajero.getId(), pasajero);
            boletosPorPasajero.computeIfAbsent(pasajero.getId(), id -> new ArrayList<>()).add(boleto);
        }

        List<Pasajero> conCupon = new ArrayList<>();
        List<PasajeroCancelacionResponse> detalle = new ArrayList<>();
        for (Pasajero pasajero : pasajerosPorId.values()) {
            String motivo;
            if (motivoNoCancelable != null) {
                motivo = motivoNoCancelable;
            } else if (pasajerosConCheckin.contains(pasajero.getId())) {
                motivo = MOTIVO_CHECKIN_REALIZADO;
            } else if (montoPagado(boletosPorPasajero.get(pasajero.getId())).signum() <= 0) {
                motivo = MOTIVO_SIN_COBRO;
            } else {
                motivo = null;
                conCupon.add(pasajero);
            }
            detalle.add(new PasajeroCancelacionResponse(
                    pasajero.getId(),
                    pasajero.getNombre(),
                    pasajero.getApellido(),
                    pasajero.getTipo() != null ? pasajero.getTipo().name() : null,
                    motivo == null,
                    motivo));
        }

        return new Evaluacion(reserva, ahora, boletos, salidaPrimerTramo, limiteCupones, motivoNoCancelable,
                List.copyOf(conCupon), List.copyOf(detalle));
    }

    private static String motivoNoCancelable(Reserva reserva, ZonedDateTime salidaPrimerTramo,
                                             ZonedDateTime limiteCancelacion, Instant ahora) {
        if (reserva.getEstado() == EstadoReserva.CANCELADA) {
            return RESERVA_YA_CANCELADA;
        }
        if (reserva.getEstado() != EstadoReserva.CONFIRMADA) {
            return RESERVA_NO_CONFIRMADA;
        }
        if (salidaPrimerTramo == null) {
            return RESERVA_SIN_VUELOS;
        }
        if (!ahora.isBefore(salidaPrimerTramo.toInstant())) {
            return VUELO_YA_SALIO;
        }
        if (ahora.isAfter(limiteCancelacion.toInstant())) {
            return FUERA_DE_PLAZO;
        }
        return null;
    }

    private static RuntimeException excepcionNoCancelable(String motivo) {
        return switch (motivo) {
            case RESERVA_YA_CANCELADA -> new ConflictoException("La reserva ya está cancelada").conCodigo(motivo);
            case RESERVA_NO_CONFIRMADA -> new ConflictoException(
                    "La reserva aún no está pagada; una compra en curso se abandona desde Compra y Reserva")
                    .conCodigo(motivo);
            case RESERVA_SIN_VUELOS -> new ReglaNegocioException("La reserva no tiene vuelos asociados").conCodigo(motivo);
            case VUELO_YA_SALIO -> new ReglaNegocioException(
                    "La reserva no se puede cancelar porque el primer vuelo ya salió").conCodigo(motivo);
            case FUERA_DE_PLAZO -> new ReglaNegocioException(
                    "La reserva solo se puede cancelar hasta 1 hora antes de la salida del primer vuelo")
                    .conCodigo(motivo);
            default -> new ReglaNegocioException("La reserva no se puede cancelar").conCodigo(motivo);
        };
    }


    private static BigDecimal montoPagado(List<Boleto> boletos) {
        BigDecimal total = BigDecimal.ZERO;
        for (Boleto boleto : boletos) {
            if (boleto.getPrecioTarifa() != null) {
                total = total.add(boleto.getPrecioTarifa());
            }
            for (BoletoExtra extra : boleto.getExtras()) {
                if (extra.getPrecioUnitario() != null) {
                    int cantidad = extra.getCantidad() != null ? extra.getCantidad() : 1;
                    total = total.add(extra.getPrecioUnitario().multiply(BigDecimal.valueOf(cantidad)));
                }
            }
        }
        return total;
    }



    private static ZonedDateTime salidaLocal(Vuelo vuelo) {
        if (vuelo == null || vuelo.getSalidaProgramada() == null) {
            return null;
        }
        return vuelo.getSalidaProgramada().atZone(zona(origen(vuelo)));
    }

    private static ZonedDateTime llegadaLocal(Vuelo vuelo) {
        if (vuelo == null || vuelo.getLlegadaProgramada() == null) {
            return null;
        }
        return vuelo.getLlegadaProgramada().atZone(zona(destino(vuelo)));
    }

    private static Aeropuerto origen(Vuelo vuelo) {
        return vuelo.getRuta() != null ? vuelo.getRuta().getOrigen() : null;
    }

    private static Aeropuerto destino(Vuelo vuelo) {
        return vuelo.getRuta() != null ? vuelo.getRuta().getDestino() : null;
    }

    private static ZoneId zona(Aeropuerto aeropuerto) {
        if (aeropuerto == null || aeropuerto.getZonaHoraria() == null || aeropuerto.getZonaHoraria().isBlank()) {
            return ZONA_POR_DEFECTO;
        }
        try {
            return ZoneId.of(aeropuerto.getZonaHoraria().trim());
        } catch (DateTimeException e) {
            return ZONA_POR_DEFECTO;
        }
    }



    private Promocion nuevoCupon(LocalDateTime ahoraUtc) {
        return Promocion.builder()
                .codigo(generarCodigoCupon())
                .tipoDescuento(TipoDescuento.PORCENTAJE)
                .valor(PORCENTAJE_CUPON)
                .vigenteDesde(ahoraUtc)
                .vigenteHasta(ahoraUtc.plusMonths(vigenciaMesesCupon))
                .usosMaximos(1)
                .usosActuales(0)
                .activa(true)
                .build();
    }

    private String generarCodigoCupon() {
        for (int intento = 0; intento < INTENTOS_CODIGO; intento++) {
            StringBuilder codigo = new StringBuilder(PREFIJO_CUPON);
            for (int i = 0; i < LARGO_SUFIJO_CUPON; i++) {
                codigo.append(ALFABETO_CUPON.charAt(random.nextInt(ALFABETO_CUPON.length())));
            }
            if (!promocionRepository.existsByCodigo(codigo.toString())) {
                return codigo.toString();
            }
        }
        throw new ConflictoException("No se pudieron emitir los cupones de reembolso; intenta nuevamente")
                .conCodigo(EMISION_CUPONES);
    }



    private CondicionesCancelacionResponse aCondiciones(Evaluacion evaluacion) {
        return new CondicionesCancelacionResponse(
                evaluacion.reserva().getCodigoReserva(),
                evaluacion.reserva().getEstado().name(),
                evaluacion.reserva().getEmailContacto(),
                evaluacion.motivoNoCancelable() == null,
                evaluacion.motivoNoCancelable(),
                conOffset(evaluacion.salidaPrimerTramo()),
                conOffset(evaluacion.limiteCupones()),
                evaluacion.pasajerosConCupon().size(),
                tramos(evaluacion.boletos()),
                evaluacion.pasajeros());
    }

    private static List<TramoCancelacionResponse> tramos(List<Boleto> boletos) {
        Map<Long, Boleto> unoPorVuelo = new LinkedHashMap<>();
        for (Boleto boleto : boletos) {
            if (boleto.getVueloId() != null) {
                unoPorVuelo.putIfAbsent(boleto.getVueloId().getId(), boleto);
            }
        }
        return unoPorVuelo.values().stream()
                .map(CancelacionService::aTramo)
                .toList();
    }

    private static TramoCancelacionResponse aTramo(Boleto boleto) {
        Vuelo vuelo = boleto.getVueloId();
        Aeropuerto origen = origen(vuelo);
        Aeropuerto destino = destino(vuelo);
        String pack = boleto.getTarifaVueloId() != null && boleto.getTarifaVueloId().getPack() != null
                ? boleto.getTarifaVueloId().getPack().getNombre()
                : null;
        return new TramoCancelacionResponse(
                boleto.getOrdenTramo(),
                boleto.getSentido() != null ? boleto.getSentido().name() : null,
                vuelo.getCodigoVuelo(),
                origen != null ? origen.getCodigoIata() : null,
                origen != null ? origen.getCiudad() : null,
                destino != null ? destino.getCodigoIata() : null,
                destino != null ? destino.getCiudad() : null,
                conOffset(salidaLocal(vuelo)),
                conOffset(llegadaLocal(vuelo)),
                pack);
    }

    private CuponReembolsoResponse aCuponResponse(CuponReembolso cupon) {
        Promocion promocion = cupon.getPromocion();
        Pasajero pasajero = cupon.getPasajero();
        boolean utilizado = !Boolean.TRUE.equals(promocion.getActiva())
                || (promocion.getUsosMaximos() != null && promocion.getUsosActuales() != null
                        && promocion.getUsosActuales() >= promocion.getUsosMaximos());
        return new CuponReembolsoResponse(
                promocion.getCodigo(),
                pasajero.getId(),
                pasajero.getNombre(),
                pasajero.getApellido(),
                promocion.getValor(),
                utc(promocion.getVigenteDesde()),
                utc(promocion.getVigenteHasta()),
                utilizado);
    }

    private static OffsetDateTime conOffset(ZonedDateTime fecha) {
        return fecha != null ? fecha.toOffsetDateTime() : null;
    }

    private static OffsetDateTime utc(LocalDateTime fecha) {
        return fecha != null ? fecha.atOffset(ZoneOffset.UTC) : null;
    }
}
