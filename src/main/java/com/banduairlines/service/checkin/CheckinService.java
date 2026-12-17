package com.banduairlines.service.checkin;

import com.banduairlines.dto.checkin.CheckinPasajeroDto;
import com.banduairlines.dto.checkin.PasajeroCheckinResponse;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.*;
import com.banduairlines.model.enums.EstadoReserva;
import com.banduairlines.model.enums.TipoPasajero;
import com.banduairlines.repository.BoletoRepository;
import com.banduairlines.repository.PasajeroRepository;
import com.banduairlines.repository.ReservaRepository;
import com.banduairlines.repository.TarjetaEmbarqueRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CheckinService {
    private static final int LARGO_CODIGO = 12;
    private static final int MAX_INTENTOS_CODIGO = 5;

    private final BoletoRepository boletoRepository;
    private final ReservaRepository reservaRepository;
    private final PasajeroRepository pasajeroRepository;
    private final TarjetaEmbarqueRepository tarjetaEmbarqueRepository;
    private final Clock clock;
    private final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    @Autowired
    public CheckinService(BoletoRepository boletoRepository, ReservaRepository reservaRepository, PasajeroRepository pasajeroRepository, TarjetaEmbarqueRepository tarjetaEmbarqueRepository) {
        this(boletoRepository, reservaRepository, pasajeroRepository, tarjetaEmbarqueRepository, Clock.systemDefaultZone());
    }

    // Solo para tests: permite fijar la hora actual
    CheckinService(BoletoRepository boletoRepository, ReservaRepository reservaRepository, PasajeroRepository pasajeroRepository, TarjetaEmbarqueRepository tarjetaEmbarqueRepository, Clock clock) {
        this.boletoRepository = boletoRepository;
        this.reservaRepository = reservaRepository;
        this.pasajeroRepository = pasajeroRepository;
        this.tarjetaEmbarqueRepository = tarjetaEmbarqueRepository;
        this.clock = clock;
    }

    @Transactional(rollbackFor = Exception.class)
    public void realizarCheckin(CheckinPasajeroDto[] cpds, Reserva reserva, Vuelo vuelo) {
        if (cpds == null || cpds.length == 0) {
            throw new ReglaNegocioException("Debe indicar al menos un pasajero");
        }

        if (reserva.getEstado() != EstadoReserva.CONFIRMADA) {
            throw new ReglaNegocioException("Solo se puede hacer check-in de una reserva confirmada");
        }
        if (!estaEnPeriodoCheckin(vuelo)) {
            throw new ReglaNegocioException("El vuelo no está en periodo de check-in");
        }
        if (tieneCheckin(reserva, vuelo)) {
            throw new ReglaNegocioException("Ya se realizó el check-in para este vuelo");
        }

        // Primero se validan todos los pasajeros; después se persiste
        for (Boleto boleto : obtenerBoletos(cpds, reserva, vuelo)) {
            tarjetaEmbarqueRepository.save(
                    new TarjetaEmbarque(null, boleto, generarCodigo(), null, LocalDateTime.now(clock)));
        }
    }

    @Transactional(readOnly = true)
    public List<PasajeroCheckinResponse> listarPasajeros(Reserva reserva) {
        Vuelo vuelo = buscarVueloParaListar(reserva);
        if (vuelo == null) {
            return List.of();
        }

        Set<Long> boletosConCheckin = tarjetaEmbarqueRepository.findByBoletoReserva(reserva).stream()
                .map(TarjetaEmbarque::getBoletoId)
                .collect(Collectors.toSet());

        return boletoRepository.findByReserva_IdOrderByOrdenTramoAscIdAsc(reserva.getId()).stream()
                .filter(boleto -> boleto.getVueloId().getId().equals(vuelo.getId()))
                .map(boleto -> new PasajeroCheckinResponse(
                        boleto.getPasajeroId().getNombre(),
                        boleto.getPasajeroId().getApellido(),
                        boletosConCheckin.contains(boleto.getId())))
                .toList();
    }

    public boolean verificarApellidos(Reserva reserva, String apellidos) {
        List<Pasajero> pasajeros = pasajeroRepository.findByReservaId(reserva.getId());
        return pasajeros.stream()
                .filter(e -> e.getTipo() == TipoPasajero.ADULTO)
                .anyMatch(e -> e.getApellido().equalsIgnoreCase(apellidos.trim()));
    }

    public Reserva obtenerReserva(String codigoReserva) {
        return reservaRepository.findByCodigoReserva(codigoReserva).orElse(null);
    }

    @Transactional(readOnly = true)
    public Vuelo buscarVueloEnPeriodoCheckin(Reserva reserva) {
        return obtenerVuelosOrdenados(reserva).stream()
                .filter(this::estaEnPeriodoCheckin)
                .filter(v -> !tieneCheckin(reserva, v))
                .findFirst()
                .orElse(null);
    }

    private Vuelo buscarVueloParaListar(Reserva reserva) {
        Vuelo habilitado = buscarVueloEnPeriodoCheckin(reserva);
        if (habilitado != null) {
            return habilitado;
        }
        LocalDateTime ahora = LocalDateTime.now(clock);
        List<Vuelo> vuelos = obtenerVuelosOrdenados(reserva);
        return vuelos.stream()
                .filter(vuelo -> vuelo.getSalidaProgramada().isAfter(ahora))
                .findFirst()
                .orElse(vuelos.isEmpty() ? null : vuelos.get(vuelos.size() - 1));
    }

    public boolean tieneCheckin(Reserva reserva, Vuelo vuelo) {
        return tarjetaEmbarqueRepository.existsByBoleto_Reserva_IdAndBoleto_VueloId(reserva.getId(), vuelo);
    }

    // Desde 48 horas hasta 1 hora antes, ambos límites incluidos
    private boolean estaEnPeriodoCheckin(Vuelo vuelo) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        LocalDateTime salida = vuelo.getSalidaProgramada();
        return !ahora.isBefore(salida.minusHours(48)) && !ahora.isAfter(salida.minusHours(1));
    }

    private List<Boleto> obtenerBoletos(CheckinPasajeroDto[] cpds, Reserva reserva, Vuelo vuelo) {
        List<Pasajero> disponibles = new ArrayList<>(pasajeroRepository.findByReservaId(reserva.getId()));
        List<Boleto> boletos = new ArrayList<>();

        for (CheckinPasajeroDto cpd : cpds) {
            if (cpd == null || cpd.nombres() == null || cpd.apellidos() == null) {
                throw new ReglaNegocioException("Cada pasajero debe tener nombres y apellidos");
            }
            Pasajero pasajero = disponibles.stream()
                    .filter(p -> p.getNombre().equalsIgnoreCase(cpd.nombres().trim())
                            && p.getApellido().equalsIgnoreCase(cpd.apellidos().trim()))
                    .findFirst()
                    .orElseThrow(() -> new ReglaNegocioException(
                            "Un pasajero no pertenece a la reserva o está repetido"));
            disponibles.remove(pasajero);

            boletos.add(boletoRepository.findByPasajeroId(pasajero).stream()
                    .filter(b -> b.getVueloId().getId().equals(vuelo.getId()))
                    .findFirst()
                    .orElseThrow(() -> new ReglaNegocioException("El pasajero no tiene boleto para este vuelo")));
        }
        return boletos;
    }

    private String generarCodigo() {
        for (int intento = 0; intento < MAX_INTENTOS_CODIGO; intento++) {
            String codigo = RANDOM.ints(LARGO_CODIGO, 0, ALFABETO.length())
                    .mapToObj(ALFABETO::charAt)
                    .collect(StringBuilder::new, StringBuilder::append, StringBuilder::append)
                    .toString();
            if (!tarjetaEmbarqueRepository.existsByCodigoEmbarque(codigo)) {
                return codigo;
            }
        }
        throw new ReglaNegocioException("No fue posible generar un código de embarque único");
    }

    private List<Vuelo> obtenerVuelosOrdenados(Reserva reserva) {
        List<Boleto> boletos = boletoRepository.findByReserva_IdOrderByOrdenTramoAscIdAsc(reserva.getId());
        return boletos.stream()
                .map(Boleto::getVueloId)
                .collect(Collectors.toMap(
                        Vuelo::getId,
                        Function.identity(),
                        (a, b) -> a))
                .values().stream()
                .sorted(Comparator.comparing(Vuelo::getSalidaProgramada))
                .toList();
    }

    @Transactional(readOnly = true)
    public Reserva obtenerReservaDeUsuario(String pnr, Long idUsuario) {
        return reservaRepository.findByCodigoReservaAndUsuario_Id(pnr, idUsuario).orElse(null);
    }
}
