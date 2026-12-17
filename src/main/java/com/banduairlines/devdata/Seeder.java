package com.banduairlines.devdata;

import com.banduairlines.model.*;
import com.banduairlines.model.enums.*;
import com.banduairlines.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class Seeder implements CommandLineRunner {

    private static final String CODIGO_RESERVA_DEMO = "BND001";
    private static final String CODIGO_VUELO_IDA = "BAD101";
    private static final String CODIGO_VUELO_VUELTA = "BAD102";

    private final AeropuertoRepository aeropuertoRepository;
    private final AvionRepository avionRepository;
    private final AsientoRepository asientoRepository;
    private final RutaRepository rutaRepository;
    private final PackTarifarioRepository packTarifarioRepository;
    private final VueloRepository vueloRepository;
    private final TarifaVueloRepository tarifaVueloRepository;
    private final UsuarioRepository usuarioRepository;
    private final ReservaRepository reservaRepository;
    private final PagoRepository pagoRepository;
    private final PasajeroRepository pasajeroRepository;
    private final BoletoRepository boletoRepository;
    private final TarjetaEmbarqueRepository tarjetaEmbarqueRepository;
    private final SeguimientoVueloRepository seguimientoVueloRepository;

    @Override
    @Transactional
    public void run(String... args) {
        LocalDateTime ahora = LocalDateTime.now();
        // Siempre dentro de la ventana de check-in: [ahora + 1h, ahora + 48h]
        LocalDateTime salidaIda = ahora.plusHours(12).withSecond(0).withNano(0);
        LocalDateTime llegadaIda = salidaIda.plusHours(2);

        LocalDateTime salidaVuelta = ahora.plusDays(5).withHour(14).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime llegadaVuelta = salidaVuelta.plusHours(2);

        Reserva reservaExistente = reservaRepository.findByCodigoReserva(CODIGO_RESERVA_DEMO).orElse(null);
        if (reservaExistente != null) {
            refrescarVueloParaCheckin(reservaExistente, salidaIda, llegadaIda);
            return;
        }

        // 1. Aeropuertos (ajustar campos si tu entidad Aeropuerto usa otros nombres)
        Aeropuerto scl = aeropuertoRepository.findAll().stream()
                .filter(a -> "SCL".equals(a.getCodigoIata()))
                .findFirst()
                .orElseGet(() -> aeropuertoRepository.save(
                        Aeropuerto.builder()
                                .codigoIata("SCL")
                                .nombre("Aeropuerto Internacional Arturo Merino Benítez")
                                .ciudad("Santiago")
                                .pais("Chile")
                                .build()
                ));

        Aeropuerto ccp = aeropuertoRepository.findAll().stream()
                .filter(a -> "CCP".equals(a.getCodigoIata()))
                .findFirst()
                .orElseGet(() -> aeropuertoRepository.save(
                        Aeropuerto.builder()
                                .codigoIata("CCP")
                                .nombre("Aeropuerto Internacional Carriel Sur")
                                .ciudad("Concepción")
                                .pais("Chile")
                                .build()
                ));

        // 2. Aeronave y Asientos
        Avion avion = avionRepository.findAll().stream()
                .filter(a -> "CC-BND".equals(a.getMatricula()))
                .findFirst()
                .orElseGet(() -> avionRepository.save(
                        Avion.builder()
                                .matricula("CC-BND")
                                .modelo("Airbus A320neo")
                                .estado(Estado.ACTIVA)
                                .build()
                ));

        Asiento asiento12A = asientoRepository.findAll().stream()
                .filter(a -> a.getAeronave().getId().equals(avion.getId())
                        && a.getFila().equals(12)
                        && "A".equals(a.getLetra()))
                .findFirst()
                .orElseGet(() -> asientoRepository.save(
                        Asiento.builder()
                                .aeronave(avion)
                                .fila(12)
                                .letra("A")
                                .claseCabina(ClaseCabina.ECONOMY)
                                .esPreferente(false)
                                .build()
                ));

        Asiento asiento14C = asientoRepository.findAll().stream()
                .filter(a -> a.getAeronave().getId().equals(avion.getId())
                        && a.getFila().equals(14)
                        && "C".equals(a.getLetra()))
                .findFirst()
                .orElseGet(() -> asientoRepository.save(
                        Asiento.builder()
                                .aeronave(avion)
                                .fila(14)
                                .letra("C")
                                .claseCabina(ClaseCabina.ECONOMY)
                                .esPreferente(false)
                                .build()
                ));

        // 3. Rutas (Ida y Vuelta)
        Ruta rutaIda = rutaRepository.findAll().stream()
                .filter(r -> r.getOrigen().getId().equals(scl.getId()) && r.getDestino().getId().equals(ccp.getId()))
                .findFirst()
                .orElseGet(() -> rutaRepository.save(
                        Ruta.builder()
                                .origen(scl)
                                .destino(ccp)
                                .distanciaKm(435)
                                .duracionMin(70)
                                .activa(true)
                                .build()
                ));

        Ruta rutaVuelta = rutaRepository.findAll().stream()
                .filter(r -> r.getOrigen().getId().equals(ccp.getId()) && r.getDestino().getId().equals(scl.getId()))
                .findFirst()
                .orElseGet(() -> rutaRepository.save(
                        Ruta.builder()
                                .origen(ccp)
                                .destino(scl)
                                .distanciaKm(435)
                                .duracionMin(70)
                                .activa(true)
                                .build()
                ));

        // 4. Pack Tarifario
        PackTarifario packStandard = packTarifarioRepository.findAll().stream()
                .filter(p -> "STANDARD".equals(p.getNombre()))
                .findFirst()
                .orElseGet(() -> packTarifarioRepository.save(
                        PackTarifario.builder()
                                .nombre("STANDARD")
                                .descripcion("Incluye equipaje de cabina y selección de asiento estándar")
                                .incluyeEquipajeCabina(true)
                                .piezasBodegaIncluidas(1)
                                .kgPorPiezaBodega(23)
                                .incluyeSeleccionAsiento(true)
                                .incluyeEmbarquePrioritario(false)
                                .permiteCambios(true)
                                .multiplicadorMillas(BigDecimal.ONE)
                                .activo(true)
                                .build()
                ));

        // 5. Vuelos (Ida disponible para check-in + Vuelta futura)
        Vuelo vueloIda = vueloRepository.save(
                Vuelo.builder()
                        .codigoVuelo(CODIGO_VUELO_IDA)
                        .ruta(rutaIda)
                        .aeronave(avion)
                        .salidaProgramada(salidaIda)
                        .llegadaProgramada(llegadaIda)
                        .estado(EstadoVuelo.PROGRAMADO)
                        .build()
        );

        Vuelo vueloVuelta = vueloRepository.save(
                Vuelo.builder()
                        .codigoVuelo(CODIGO_VUELO_VUELTA)
                        .ruta(rutaVuelta)
                        .aeronave(avion)
                        .salidaProgramada(salidaVuelta)
                        .llegadaProgramada(llegadaVuelta)
                        .estado(EstadoVuelo.PROGRAMADO)
                        .build()
        );

        seguimientoVueloRepository.save(
                SeguimientoVuelo.iniciar(vueloIda.getId(), CODIGO_VUELO_IDA, "SCL", "CCP", salidaIda, llegadaIda, ahora)
        );
        seguimientoVueloRepository.save(
                SeguimientoVuelo.iniciar(vueloVuelta.getId(), CODIGO_VUELO_VUELTA, "CCP", "SCL", salidaVuelta, llegadaVuelta, ahora)
        );

        // 6. Tarifas de Vuelo
        BigDecimal precioTramo = new BigDecimal("65000.00");

        TarifaVuelo tarifaIda = tarifaVueloRepository.save(
                TarifaVuelo.builder()
                        .vuelo(vueloIda)
                        .claseCabina(ClaseCabina.ECONOMY)
                        .pack(packStandard)
                        .precio(precioTramo)
                        .build()
        );

        TarifaVuelo tarifaVuelta = tarifaVueloRepository.save(
                TarifaVuelo.builder()
                        .vuelo(vueloVuelta)
                        .claseCabina(ClaseCabina.ECONOMY)
                        .pack(packStandard)
                        .precio(precioTramo)
                        .build()
        );

        // 7. Usuario y Reserva a nombre de Juan Marcos Perez Rojas
        Usuario usuario = usuarioRepository.findAll().stream()
                .filter(u -> "juan.perez@banduairlines.com".equals(u.getEmail()))
                .findFirst()
                .orElseGet(() -> usuarioRepository.save(
                        Usuario.builder()
                                .email("juan.perez@banduairlines.com")
                                .passwordHash("$2a$10$dummyHashedPasswordForSeederOnly1234567890")
                                .rol(RolUsuario.PASAJERO)
                                .nombre("Juan Marcos")
                                .apellido("Perez Rojas")
                                .tipoDocumento(TipoDocumento.RUT)
                                .numeroDocumento("15.432.876-9")
                                .fechaNacimiento(LocalDate.of(1988, 5, 14))
                                .telefono("+56987654321")
                                .activo(true)
                                .build()
                ));

        BigDecimal total = precioTramo.multiply(BigDecimal.valueOf(2));

        Reserva reserva = reservaRepository.save(
                Reserva.builder()
                        .codigoReserva(CODIGO_RESERVA_DEMO)
                        .usuario(usuario)
                        .emailContacto("juan.perez@banduairlines.com")
                        .telefonoContacto("+56987654321")
                        .estado(EstadoReserva.CONFIRMADA)
                        .subtotal(total)
                        .descuento(BigDecimal.ZERO)
                        .total(total)
                        .moneda("CLP")
                        .build()
        );

        pagoRepository.save(
                Pago.builder()
                        .reserva(reserva)
                        .monto(total)
                        .moneda("CLP")
                        .estado(EstadoPago.PAGADO)
                        .medioPago("WEBPAY")
                        .fechaPago(ahora.minusDays(2))
                        .build()
        );

        // 8. Pasajero (ADULTO requerido por CheckinService.verificarApellidos)
        Pasajero pasajero = pasajeroRepository.save(
                Pasajero.builder()
                        .reserva(reserva)
                        .tipo(TipoPasajero.ADULTO)
                        .nombre("Juan Marcos")
                        .apellido("Perez Rojas")
                        .tipoDocumento(TipoDocumento.RUT)
                        .numeroDocumento("15.432.876-9")
                        .fechaNacimiento(LocalDate.of(1988, 5, 14))
                        .build()
        );

        // 9. Boletos (Tramo 1: IDA - disponible para check-in; Tramo 2: VUELTA)
        boletoRepository.save(
                Boleto.builder()
                        .reserva(reserva)
                        .pasajeroId(pasajero)
                        .vueloId(vueloIda)
                        .tarifaVueloId(tarifaIda)
                        .asientoId(asiento12A)
                        .sentido(Sentido.IDA)
                        .ordenTramo(1)
                        .precioTarifa(precioTramo)
                        .build()
        );

        boletoRepository.save(
                Boleto.builder()
                        .reserva(reserva)
                        .pasajeroId(pasajero)
                        .vueloId(vueloVuelta)
                        .tarifaVueloId(tarifaVuelta)
                        .asientoId(asiento14C)
                        .sentido(Sentido.VUELTA)
                        .ordenTramo(2)
                        .precioTarifa(precioTramo)
                        .build()
        );

        log.info("Seeder listo -> Reserva: {} | Pasajero: Juan Marcos Perez Rojas | Vuelo en ventana check-in: {} (salida: {})",
                CODIGO_RESERVA_DEMO, CODIGO_VUELO_IDA, salidaIda);
    }

    /**
     * En reinicios posteriores de la aplicación con PostgreSQL persistente,
     * actualiza la fecha del vuelo de ida para que siempre este dentro de las próximas 48h
     * y limpia tarjetas de embarque previas de ese vuelo para mantener el check-in disponible.
     */
    private void refrescarVueloParaCheckin(Reserva reserva, LocalDateTime nuevaSalida, LocalDateTime nuevaLlegada) {
        List<Boleto> boletos = boletoRepository.findByReserva_IdOrderByOrdenTramoAscIdAsc(reserva.getId());
        if (boletos.isEmpty()) {
            return;
        }

        Boleto boletoIda = boletos.get(0);
        Vuelo vueloIda = boletoIda.getVueloId();

        vueloIda.setSalidaProgramada(nuevaSalida);
        vueloIda.setLlegadaProgramada(nuevaLlegada);
        vueloIda.setEstado(EstadoVuelo.PROGRAMADO);
        vueloRepository.save(vueloIda);

        seguimientoVueloRepository.findByVueloId(vueloIda.getId()).ifPresent(seg -> {
            seg.sincronizar(vueloIda.getCodigoVuelo(), "SCL", "CCP", nuevaSalida, nuevaLlegada);
            seguimientoVueloRepository.save(seg);
        });

        List<TarjetaEmbarque> tarjetasPrevias = tarjetaEmbarqueRepository.findByBoletoVueloId(vueloIda);
        if (!tarjetasPrevias.isEmpty()) {
            tarjetaEmbarqueRepository.deleteAll(tarjetasPrevias);
        }

        log.info("Vuelo {} de reserva {} actualizado para check-in disponible (nueva salida: {})",
                vueloIda.getCodigoVuelo(), reserva.getCodigoReserva(), nuevaSalida);
    }
}