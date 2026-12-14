package com.banduairlines.service.checkin;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.banduairlines.dto.checkin.PeticionReservaQuery;
import com.banduairlines.dto.checkin.TarjetaResponseDTO;
import com.banduairlines.model.Aeropuerto;
import com.banduairlines.model.Asiento;
import com.banduairlines.model.Boleto;
import com.banduairlines.model.Pasajero;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.TarjetaEmbarque;
import com.banduairlines.model.Vuelo;
import com.banduairlines.repository.ReservaRepository;
import com.banduairlines.repository.TarjetaEmbarqueRepository;
import com.banduairlines.security.UsuarioActual;

@Service
public class TarjetasService {

    // Minutos antes de la salida programada (IMPORTANTE)
    private static final int MINUTOS_SALA = 40;
    private static final int MINUTOS_CIERRE_EMBARQUE = 15;

    private final ReservaRepository reservaRepository;
    private final TarjetaEmbarqueRepository tarjetaEmbarqueRepository;
    private final UsuarioActual usuarioActual;

    public TarjetasService(ReservaRepository reservaRepository, TarjetaEmbarqueRepository tarjetaEmbarqueRepository, UsuarioActual usuarioActual) {
        this.reservaRepository = reservaRepository;
        this.tarjetaEmbarqueRepository = tarjetaEmbarqueRepository;
        this.usuarioActual = usuarioActual;
    }

    @Transactional(readOnly = true)
    public List<TarjetaResponseDTO> getTarjetasUsuarioRegistrado(String codigoPnr){
        Long idUsuario = usuarioActual.exigirId();
        return reservaRepository.findByCodigoReservaAndUsuario_Id(codigoPnr, idUsuario)
            .map(this::getTarjetas)
            .orElse(List.of()); //Error 404
    }

    
    @Transactional(readOnly = true)
    public List<TarjetaResponseDTO> getTarjetasUsuarioNoRegistrado(PeticionReservaQuery dto){
        return reservaRepository.findByCodigoReservaAndEmailContacto(dto.codigoPnr(), dto.correoElectronico())
            .map(this::getTarjetas)
            .orElse(List.of()); //Error 404
    }

    // Pasajero por tramo.
    private List<TarjetaResponseDTO> getTarjetas(Reserva reserva){
        // Sortear por salida programada y por usuario
        return tarjetaEmbarqueRepository.findByBoletoReserva(reserva).stream()
            .sorted(Comparator
                .comparing((TarjetaEmbarque t) -> t.getBoleto().getPasajeroId().getId())
                .thenComparing(t -> t.getBoleto().getVueloId().getSalidaProgramada()))
            .map(this::formarTarjeta)
            .toList();
    }

    private TarjetaResponseDTO formarTarjeta(TarjetaEmbarque tarjeta){
        Boleto boleto = tarjeta.getBoleto();
        Vuelo vuelo = boleto.getVueloId();
        Aeropuerto origen = vuelo.getRuta().getOrigen();
        Aeropuerto destino = vuelo.getRuta().getDestino();
        Pasajero pasajero = boleto.getPasajeroId();
        Asiento asiento = boleto.getAsientoId();
        LocalDateTime salida = vuelo.getSalidaProgramada();

        return new TarjetaResponseDTO(
            boleto.getReserva().getCodigoReserva(),
            origen.getCiudad(),
            destino.getCiudad(),
            pasajero.getNombre(),
            pasajero.getApellido(),
            origen.getPais(),
            destino.getPais(),
            vuelo.getCodigoVuelo(),
            salida.toLocalDate(),
            salida.minusMinutes(MINUTOS_SALA).toLocalTime(),
            salida.minusMinutes(MINUTOS_CIERRE_EMBARQUE).toLocalTime(),
            tarjeta.getPuertaEmbarque(),
            asiento != null ? asiento.getFila() + asiento.getLetra() : null, // A15
            tarjeta.getCodigoEmbarque()
        );
    }

}
