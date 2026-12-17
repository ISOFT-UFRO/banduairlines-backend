package com.banduairlines.service.busqueda;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banduairlines.dto.busqueda.ClaseCabinaDisponibilidadResponse;
import com.banduairlines.dto.busqueda.SeleccionCotizacionRequest;
import com.banduairlines.exception.ReglaNegocioException;
import com.banduairlines.model.TarifaVuelo;
import com.banduairlines.model.enums.ClaseCabina;
import com.banduairlines.repository.TarifaVueloRepository;
import com.banduairlines.service.impl.CotizacionServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CotizacionServiceImplTest {

    @Mock private TarifaVueloRepository tarifaVueloRepository;
    @Mock private BusquedaVueloService busquedaVueloService;

    @InjectMocks
    private CotizacionServiceImpl servicio;

    @Test
    void desglosaElTotalPorTipoDePasajero() {
        when(tarifaVueloRepository.buscarTarifasActivasPorVuelo(7L)).thenReturn(List.of(
                tarifa(10L, ClaseCabina.ECONOMY, "45990"), tarifa(11L, ClaseCabina.ECONOMY, "79990")));
        when(busquedaVueloService.obtenerClasesCabinaDisponibles(7L, 3L)).thenReturn(List.of(cabina("ECONOMY", true)));

        var cotizacion = servicio.calcularCotizacion(solicitud(11L, "economy", 2, 1, 1));

        assertThat(cotizacion.getTarifaId()).isEqualTo(11L);
        assertThat(cotizacion.getClaseCabina()).isEqualTo("ECONOMY");
        assertThat(cotizacion.getSubtotalAdultos()).isEqualByComparingTo("159980");
        assertThat(cotizacion.getSubtotalNinos()).isEqualByComparingTo("79990");
        assertThat(cotizacion.getSubtotalBebes()).isEqualByComparingTo("79990");
        assertThat(cotizacion.getImpuestos()).isEqualByComparingTo("0");
        assertThat(cotizacion.getPrecioTotal()).isEqualByComparingTo("319960");
    }

    @Test
    void rechazaTarifaQueNoEsDelVuelo() {
        when(tarifaVueloRepository.buscarTarifasActivasPorVuelo(7L)).thenReturn(List.of(tarifa(10L, ClaseCabina.ECONOMY, "45990")));

        assertThatThrownBy(() -> servicio.calcularCotizacion(solicitud(99L, "ECONOMY", 1, 0, 0)))
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo("TARIFA_NO_DISPONIBLE");
    }

    @Test
    void rechazaClaseQueNoCorrespondeALaTarifa() {
        when(tarifaVueloRepository.buscarTarifasActivasPorVuelo(7L)).thenReturn(List.of(tarifa(10L, ClaseCabina.ECONOMY, "45990")));

        assertThatThrownBy(() -> servicio.calcularCotizacion(solicitud(10L, "BUSINESS", 1, 0, 0)))
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo("CLASE_CABINA_NO_CORRESPONDE");
    }

    @Test
    void rechazaCabinaSinCupoParaElGrupo() {
        when(tarifaVueloRepository.buscarTarifasActivasPorVuelo(7L)).thenReturn(List.of(tarifa(10L, ClaseCabina.ECONOMY, "45990")));
        when(busquedaVueloService.obtenerClasesCabinaDisponibles(7L, 4L)).thenReturn(List.of(cabina("ECONOMY", false)));

        assertThatThrownBy(() -> servicio.calcularCotizacion(solicitud(10L, "ECONOMY", 3, 1, 0)))
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo("CABINA_SIN_CUPO");
    }

    private static TarifaVuelo tarifa(Long id, ClaseCabina clase, String precio) {
        return TarifaVuelo.builder().id(id).claseCabina(clase).precio(new BigDecimal(precio)).build();
    }

    private static ClaseCabinaDisponibilidadResponse cabina(String clase, boolean disponible) {
        return ClaseCabinaDisponibilidadResponse.builder().claseCabina(clase).disponible(disponible).build();
    }

    private static SeleccionCotizacionRequest solicitud(Long tarifaId, String clase, int adultos, int ninos, int bebes) {
        SeleccionCotizacionRequest request = new SeleccionCotizacionRequest();
        request.setVueloId(7L);
        request.setTarifaId(tarifaId);
        request.setClaseCabina(clase);
        request.setCantidadAdultos(adultos);
        request.setCantidadNinos(ninos);
        request.setCantidadBebes(bebes);
        return request;
    }
}
