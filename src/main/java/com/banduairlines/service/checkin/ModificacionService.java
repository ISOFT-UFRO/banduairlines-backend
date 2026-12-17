package com.banduairlines.service.checkin;

import com.banduairlines.dto.checkin.ModificacionDto;
import com.banduairlines.dto.checkin.ModificacionUsuarioDto;
import com.banduairlines.dto.checkin.PasajeroModificacionDto;
import com.banduairlines.exception.ConflictoException;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.exception.ValidacionException;
import com.banduairlines.model.Asiento;
import com.banduairlines.model.Boleto;
import com.banduairlines.model.Extra;
import com.banduairlines.model.Pasajero;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.Usuario;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.enums.EstadoReserva;
import com.banduairlines.model.enums.TipoPasajero;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.CatalogoReservaRepository;
import com.banduairlines.repository.PasajeroRepository;
import com.banduairlines.repository.ReservaRepository;
import com.banduairlines.service.reserva.AsientosReserva;
import com.banduairlines.service.reserva.CalculadoraTotalReserva;
import com.banduairlines.service.reserva.ReservaAcceso;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ModificacionService {
    private static final int HORAS_ANTES_CHECKIN = 48;
    private static final int HORAS_ANTES_SALIDA = 1;
    private static final String ASIENTO_NO_DISPONIBLE = "ASIENTO_NO_DISPONIBLE";

    private final CheckinService checkinService;
    private final ReservaRepository reservaRepository;
    private final BoletoRepository boletoRepository;
    private final PasajeroRepository pasajeroRepository;
    private final CatalogoReservaRepository catalogoReservaRepository;
    private final AsientosReserva asientosReserva;
    private final CalculadoraTotalReserva calculadora;
    private final Clock clock;

    public ModificacionService(CheckinService checkinService,
                               ReservaRepository reservaRepository,
                               BoletoRepository boletoRepository,
                               PasajeroRepository pasajeroRepository,
                               CatalogoReservaRepository catalogoReservaRepository,
                               AsientosReserva asientosReserva,
                               CalculadoraTotalReserva calculadora,
                               Clock clock) {
        this.checkinService = checkinService;
        this.reservaRepository = reservaRepository;
        this.boletoRepository = boletoRepository;
        this.pasajeroRepository = pasajeroRepository;
        this.catalogoReservaRepository = catalogoReservaRepository;
        this.asientosReserva = asientosReserva;
        this.calculadora = calculadora;
        this.clock = clock;
    }

    @Transactional(rollbackFor = Exception.class)
    public void modificarAsientos(ModificacionDto modificacion) {
        exigirPasajerosSinRepetir(modificacion.pasajeros());

        Reserva reserva = checkinService.obtenerReserva(modificacion.pnr());
        if (reserva == null || !checkinService.verificarApellidos(reserva, modificacion.apellidos())) {
            throw new RecursoNoEncontradoException("No hay reservas registradas bajo estos datos");
        }

        aplicarCambio(reserva, null, modificacion.pasajeros(), null);
    }

    @Transactional(rollbackFor = Exception.class)
    public void modificarAsientosUsuario(Long usuarioId, ModificacionUsuarioDto modificacion) {
        exigirPasajerosSinRepetir(modificacion.pasajeros());

        ReservaVuelo proximo = reservaRepository.findByUsuarioId(usuarioId).stream()
                .filter(reserva -> reserva.getEstado() == EstadoReserva.CONFIRMADA)
                .map(reserva -> {
                    Vuelo vuelo = checkinService.buscarVueloEnPeriodoCheckin(reserva);
                    return vuelo != null ? new ReservaVuelo(reserva, vuelo) : null;
                })
                .filter(Objects::nonNull)
                .min(Comparator
                        .comparing((ReservaVuelo rv) -> rv.vuelo().getSalidaProgramada())
                        .thenComparing(rv -> rv.reserva().getId()))
                .orElseThrow(() -> new ReglaNegocioException(
                        "No hay reservas con vuelos elegibles para modificar asientos"));

        aplicarCambio(proximo.reserva(), usuarioId, modificacion.pasajeros(), proximo.vuelo());
    }

    private void aplicarCambio(Reserva reserva, Long usuarioId, List<PasajeroModificacionDto> pasajeros,
                               Vuelo vueloSeleccionado) {
        reserva = reservaRepository.findByIdForUpdate(reserva.getId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No hay reservas registradas bajo estos datos"));
        if (usuarioId != null && !perteneceAlUsuario(reserva, usuarioId)) {
            throw new RecursoNoEncontradoException("No hay reservas registradas bajo estos datos");
        }
        if (reserva.getEstado() != EstadoReserva.CONFIRMADA) {
            throw new ReglaNegocioException("Solo se puede cambiar el asiento de una reserva confirmada");
        }

        List<Boleto> boletos = boletoRepository.findByReserva_IdOrderByOrdenTramoAscIdAsc(reserva.getId());
        Vuelo vuelo = vueloSeleccionado == null
                ? obtenerVueloVigente(boletos)
                : obtenerVueloDeReserva(boletos, vueloSeleccionado);
        catalogoReservaRepository.bloquearVuelo(vuelo.getId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Vuelo", vuelo.getId()));

        if (!estaEnVentanaDeModificacion(vuelo)) {
            throw new ReglaNegocioException("Debe faltar al menos una hora para la salida del vuelo");
        }
        if (checkinService.tieneCheckin(reserva, vuelo)) {
            throw new ReglaNegocioException(
                    "No se puede cambiar el asiento porque ya se emitieron tarjetas de embarque para este tramo");
        }

        List<Boleto> boletosDelVuelo = boletos.stream()
                .filter(b -> b.getVueloId().getId().equals(vuelo.getId()))
                .toList();
        actualizarAsientos(pasajeros, reserva, boletos, boletosDelVuelo, vuelo);
    }

    private boolean perteneceAlUsuario(Reserva reserva, Long usuarioId) {
        Usuario usuario = reserva.getUsuario();
        return usuario != null && usuario.getId().equals(usuarioId);
    }

    private Vuelo obtenerVueloDeReserva(List<Boleto> boletos, Vuelo vueloSeleccionado) {
        return boletos.stream()
                .map(Boleto::getVueloId)
                .filter(vuelo -> vuelo.getId().equals(vueloSeleccionado.getId()))
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Vuelo", vueloSeleccionado.getId()));
    }

    private void exigirPasajerosSinRepetir(List<PasajeroModificacionDto> pasajeros) {
        Set<List<String>> claves = new HashSet<>();
        for (PasajeroModificacionDto pasajero : pasajeros) {
            List<String> clave = List.of(
                    pasajero.nombres().trim().toUpperCase(Locale.ROOT),
                    pasajero.apellidos().trim().toUpperCase(Locale.ROOT));
            if (!claves.add(clave)) {
                throw new ValidacionException("Un pasajero no puede aparecer más de una vez");
            }
        }
    }

    private Vuelo obtenerVueloVigente(List<Boleto> boletos) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        return boletos.stream()
                .map(Boleto::getVueloId)
                .collect(Collectors.toMap(Vuelo::getId, Function.identity(), (a, b) -> a))
                .values().stream()
                .sorted(Comparator.comparing(Vuelo::getSalidaProgramada))
                .filter(v -> estaEnVentanaDeModificacion(v, ahora))
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException(
                        "Fuera del periodo habilitado para modificar asientos"));
    }

    private boolean estaEnVentanaDeModificacion(Vuelo vuelo) {
        return estaEnVentanaDeModificacion(vuelo, LocalDateTime.now(clock));
    }

    private boolean estaEnVentanaDeModificacion(Vuelo vuelo, LocalDateTime ahora) {
        LocalDateTime salida = vuelo.getSalidaProgramada();
        return !ahora.isBefore(salida.minusHours(HORAS_ANTES_CHECKIN))
                && !ahora.isAfter(salida.minusHours(HORAS_ANTES_SALIDA));
    }

    private void actualizarAsientos(List<PasajeroModificacionDto> pasajeros, Reserva reserva, List<Boleto> boletos,
                                    List<Boleto> boletosDelVuelo, Vuelo vuelo) {
        List<Pasajero> pasajerosDisponibles = new ArrayList<>(
                pasajeroRepository.findByReserva_IdOrderByIdAsc(reserva.getId()));
        Map<Long, Boleto> boletoPorPasajero = new HashMap<>();
        Map<Boleto, Asiento> asientosFinales = new LinkedHashMap<>();

        for (Boleto boleto : boletosDelVuelo) {
            boletoPorPasajero.put(boleto.getPasajeroId().getId(), boleto);
            asientosFinales.put(boleto, boleto.getAsientoId());
        }

        List<Asiento> asientosAeronave = catalogoReservaRepository
                .asientosDeAeronave(vuelo.getAeronave().getId());
        Optional<Extra> preferente = asientosReserva.precioPreferente();
        Set<Long> asientosTomados = new HashSet<>(boletoRepository.asientosTomadosPorOtras(
                vuelo.getId(), reserva.getId(), EstadoReserva.CONFIRMADA, ReservaAcceso.ABIERTAS,
                LocalDateTime.now(clock)));
        Map<Boleto, Extra> cargosAsiento = new LinkedHashMap<>();

        for (PasajeroModificacionDto pasajeroDto : pasajeros) {
            Pasajero pasajero = pasajerosDisponibles.stream()
                    .filter(p -> p.getNombre().equalsIgnoreCase(pasajeroDto.nombres().trim())
                            && p.getApellido().equalsIgnoreCase(pasajeroDto.apellidos().trim()))
                    .findFirst()
                    .orElseThrow(() -> new ReglaNegocioException(
                            "Un pasajero no pertenece a la reserva o está repetido"));
            pasajerosDisponibles.remove(pasajero);

            Boleto boleto = boletoPorPasajero.get(pasajero.getId());
            if (boleto == null) {
                throw new ReglaNegocioException("El pasajero no tiene boleto para el tramo vigente");
            }
            if (pasajero.getTipo() == TipoPasajero.BEBE) {
                throw new ReglaNegocioException("Los bebés viajan en brazos de su adulto y no ocupan asiento");
            }

            String codigo = pasajeroDto.asiento().trim().toUpperCase(Locale.ROOT);
            Asiento asiento = asientosAeronave.stream()
                    .filter(a -> AsientosReserva.codigo(a).equalsIgnoreCase(codigo))
                    .findFirst()
                    .orElseThrow(() -> asientoNoDisponible(codigo, boleto, "no existe en la aeronave"));
            if (asiento.getClaseCabina() != boleto.getTarifaVueloId().getClaseCabina()) {
                throw asientoNoDisponible(codigo, boleto, "no pertenece a la cabina del boleto");
            }

            Extra cargo = null;
            if (AsientosReserva.precio(asiento, boleto.getTarifaVueloId().getPack(), preferente).isEmpty()) {
                throw asientoNoDisponible(codigo, boleto, "no tiene precio configurado");
            }
            if (!AsientosReserva.incluidoEnPack(asiento, boleto.getTarifaVueloId().getPack())) {
                cargo = preferente.orElseThrow(() -> asientoNoDisponible(codigo, boleto,
                        "no tiene precio configurado"));
            }
            if (boletosDelVuelo.stream()
                    .anyMatch(otro -> !otro.getPasajeroId().getId().equals(pasajero.getId())
                            && otro.getAsientoId() != null
                            && otro.getAsientoId().getId().equals(asiento.getId()))) {
                throw asientoNoDisponible(codigo, boleto, "ya está asignado a otro pasajero de esta reserva");
            }
            if (asientosTomados.contains(asiento.getId())) {
                throw asientoNoDisponible(codigo, boleto, "ya fue tomado por otra compra");
            }

            asientosFinales.put(boleto, asiento);
            cargosAsiento.put(boleto, cargo);
        }

        exigirAsientosUnicos(asientosFinales);
        cargosAsiento.forEach((boleto, cargo) -> AsientosReserva.asignar(boleto, asientosFinales.get(boleto), cargo));
        boletoRepository.saveAll(cargosAsiento.keySet());

        CalculadoraTotalReserva.Resultado total = calculadora.calcular(boletos, reserva.getPromocion(), false);
        calculadora.aplicar(reserva, total);
        reservaRepository.save(reserva);
    }

    private void exigirAsientosUnicos(Map<Boleto, Asiento> asientosFinales) {
        Set<Long> usados = new HashSet<>();
        for (Asiento asiento : asientosFinales.values()) {
            if (asiento != null && !usados.add(asiento.getId())) {
                throw new ConflictoException("Un asiento no puede estar asignado a más de un pasajero")
                        .conCodigo(ASIENTO_NO_DISPONIBLE);
            }
        }
    }

    private ConflictoException asientoNoDisponible(String codigo, Boleto boleto, String motivo) {
        return new ConflictoException("El asiento " + codigo + " del vuelo "
                + boleto.getVueloId().getCodigoVuelo() + " " + motivo).conCodigo(ASIENTO_NO_DISPONIBLE);
    }

    private record ReservaVuelo(Reserva reserva, Vuelo vuelo) {
    }
}
