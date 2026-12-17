package com.banduairlines.service.impl;

import com.banduairlines.dto.busqueda.DetalleCotizacionResponse;
import com.banduairlines.dto.busqueda.SeleccionCotizacionRequest;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.TarifaVuelo;
import com.banduairlines.repository.TarifaVueloRepository;
import com.banduairlines.service.busqueda.BusquedaVueloService;
import com.banduairlines.service.busqueda.CotizacionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Cotiza una tarifa de un vuelo para el grupo de pasajeros (RF-08).
 * Cada pasajero paga la tarifa del tramo, igual que los boletos que crea Reserva,
 * y el precio de la tarifa ya incluye tasas, por lo que los impuestos van en cero.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CotizacionServiceImpl implements CotizacionService {

    // --- Dependencias ---

    private final TarifaVueloRepository tarifaVueloRepository;
    private final BusquedaVueloService busquedaVueloService;

    // --- Lógica de Negocio ---

    @Override
    public DetalleCotizacionResponse calcularCotizacion(SeleccionCotizacionRequest request) {
        TarifaVuelo tarifa = tarifaVueloRepository.buscarTarifasActivasPorVuelo(request.getVueloId()).stream()
                .filter(t -> t.getId().equals(request.getTarifaId()))
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException("La tarifa seleccionada no está disponible para el vuelo")
                        .conCodigo("TARIFA_NO_DISPONIBLE"));

        String claseCabina = tarifa.getClaseCabina().name();
        if (!claseCabina.equalsIgnoreCase(request.getClaseCabina().trim())) {
            throw new ReglaNegocioException("La tarifa seleccionada no corresponde a la clase " + request.getClaseCabina())
                    .conCodigo("CLASE_CABINA_NO_CORRESPONDE");
        }

        long asientosNecesarios = (long) request.getCantidadAdultos() + request.getCantidadNinos();
        boolean hayCupo = busquedaVueloService.obtenerClasesCabinaDisponibles(request.getVueloId(), asientosNecesarios)
                .stream()
                .anyMatch(c -> c.claseCabina().equals(claseCabina) && c.disponible());
        if (!hayCupo) {
            throw new ReglaNegocioException("No quedan asientos suficientes en " + claseCabina + " para el grupo")
                    .conCodigo("CABINA_SIN_CUPO");
        }

        BigDecimal precio = tarifa.getPrecio().setScale(0, RoundingMode.HALF_UP);
        BigDecimal subtotalAdultos = precio.multiply(BigDecimal.valueOf(request.getCantidadAdultos()));
        BigDecimal subtotalNinos = precio.multiply(BigDecimal.valueOf(request.getCantidadNinos()));
        BigDecimal subtotalBebes = precio.multiply(BigDecimal.valueOf(request.getCantidadBebes()));

        DetalleCotizacionResponse response = new DetalleCotizacionResponse();
        response.setVueloId(request.getVueloId());
        response.setTarifaId(tarifa.getId());
        response.setClaseCabina(claseCabina);
        response.setSubtotalAdultos(subtotalAdultos);
        response.setSubtotalNinos(subtotalNinos);
        response.setSubtotalBebes(subtotalBebes);
        response.setImpuestos(BigDecimal.ZERO);
        response.setPrecioTotal(subtotalAdultos.add(subtotalNinos).add(subtotalBebes));
        return response;
    }
}
