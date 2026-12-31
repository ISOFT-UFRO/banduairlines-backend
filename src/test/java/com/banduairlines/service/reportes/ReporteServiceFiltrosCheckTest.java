package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.AgrupacionTemporal;
import com.banduairlines.dto.reportes.FiltroEstadisticasRequest;
import com.banduairlines.model.enums.ClaseCabina;
import com.banduairlines.model.enums.EstadoPago;
import com.banduairlines.model.enums.EstadoReserva;
import com.banduairlines.model.enums.TipoPasajero;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ReporteServiceFiltrosCheckTest {

    @Autowired
    private ReporteService reporteService;

    @Test
    void verificarFiltrosSemanalSinOpcionales() {
        var resp = reporteService.obtener(new FiltroEstadisticasRequest(
                LocalDate.of(2026, 12, 2),
                LocalDate.of(2026, 12, 31),
                AgrupacionTemporal.SEMANAL,
                null, null, null, null, null, null, null, null));

        assertThat(resp.totalVentas()).isPositive();
        assertThat(resp.ingresosTotales()).isPositive();
        assertThat(resp.ocupacionAsientos().capacidadAsientos()).isPositive();
        assertThat(resp.ocupacionAsientos().asientosOcupados()).isPositive();
        assertThat(resp.ocupacionAsientos().porcentajeOcupacion()).isPositive();
        assertThat(resp.serieTemporal()).isNotEmpty();
        assertThat(resp.rutasMasUtilizadas()).isNotEmpty();
        assertThat(resp.tarifasYClases()).isNotEmpty();
    }

    @Test
    void verificarFiltrosConTodosLosOpcionales() {
        var resp = reporteService.obtener(new FiltroEstadisticasRequest(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                AgrupacionTemporal.DIARIA,
                1L, "scl", "anf",
                EstadoReserva.CONFIRMADA,
                EstadoPago.PAGADO,
                TipoPasajero.ADULTO,
                1L,
                ClaseCabina.ECONOMY));

        assertThat(resp).isNotNull();
        assertThat(resp.estadosReserva()).hasSize(EstadoReserva.values().length);
        assertThat(resp.estadosPago()).hasSize(EstadoPago.values().length);
        assertThat(resp.tiposPasajero()).hasSize(TipoPasajero.values().length);
    }

    @Test
    void verificarFiltrosSinDatosEnRangoDevuelveCerosYListasVacias() {
        var resp = reporteService.obtener(new FiltroEstadisticasRequest(
                LocalDate.of(2020, 1, 1),
                LocalDate.of(2020, 1, 10),
                AgrupacionTemporal.SEMANAL,
                null, null, null, null, null, null, null, null));

        assertThat(resp.totalVentas()).isZero();
        assertThat(resp.ingresosTotales()).isZero();
        assertThat(resp.ocupacionAsientos().asientosOcupados()).isZero();
        assertThat(resp.ocupacionAsientos().capacidadAsientos()).isZero();
        assertThat(resp.ocupacionAsientos().porcentajeOcupacion()).isZero();
        assertThat(resp.serieTemporal()).isEmpty();
        assertThat(resp.rutasMasUtilizadas()).isEmpty();
        assertThat(resp.tarifasYClases()).isEmpty();
    }

    @Test
    void verificarFiltrosSinFechasNiOpcionales() {
        var resp = reporteService.obtener(null);
        assertThat(resp).isNotNull();
    }
}
