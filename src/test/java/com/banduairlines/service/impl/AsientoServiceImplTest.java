package com.banduairlines.service.impl;

import com.banduairlines.dto.admin.AsientoRequest;
import com.banduairlines.dto.admin.AsientoResponse;
import com.banduairlines.exception.ConflictoException;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.model.Asiento;
import com.banduairlines.model.Avion;
import com.banduairlines.model.enums.ClaseCabina;
import com.banduairlines.repository.AsientoRepository;
import com.banduairlines.repository.AvionRepository;
import com.banduairlines.service.tracking.RelojOperacional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AsientoServiceImplTest {

    @Mock
    private AsientoRepository asientoRepository;

    @Mock
    private AvionRepository avionRepository;

    @Mock
    private RelojOperacional reloj;

    @InjectMocks
    private AsientoServiceImpl asientoService;

    private Avion avion;
    private Asiento asiento;
    private AsientoResponse respuestaEsperada;

    @BeforeEach
    void preparar() {
        avion = Avion.builder()
                .id(1L)
                .matricula("XA-123")
                .build();

        asiento = Asiento.builder()
                .id(10L)
                .aeronave(avion)
                .fila(1)
                .letra("A")
                .claseCabina(ClaseCabina.BUSINESS)
                .esPreferente(true)
                .build();

        respuestaEsperada = new AsientoResponse(
                10L, 1L, 1, "A", ClaseCabina.BUSINESS, true);
    }

    @Test
    void obtenerAsientosPorAeronave_retornaLista() {
        when(asientoRepository.findByAeronaveId(1L))
                .thenReturn(List.of(asiento));

        List<AsientoResponse> resultado = asientoService.obtenerAsientosPorAeronave(1L);

        assertThat(resultado).containsExactly(respuestaEsperada);
        verify(asientoRepository).findByAeronaveId(1L);
    }

    @Test
    void obtenerAsientosPorAeronave_listaVacia() {
        when(asientoRepository.findByAeronaveId(99L))
                .thenReturn(List.of());

        assertThat(asientoService.obtenerAsientosPorAeronave(99L))
                .isEmpty();
    }

    @Test
    void obtenerAsientosPorClase_retornaFiltrados() {
        when(asientoRepository.findByAeronaveIdAndClaseCabina(
                1L, ClaseCabina.BUSINESS))
                .thenReturn(List.of(asiento));

        List<AsientoResponse> resultado = asientoService.obtenerAsientosPorClase(
                1L, ClaseCabina.BUSINESS);

        assertThat(resultado).containsExactly(respuestaEsperada);

        verify(asientoRepository).findByAeronaveIdAndClaseCabina(
                1L, ClaseCabina.BUSINESS);
    }

    @Test
    void crearAsiento_exitoso() {
        when(avionRepository.findById(1L))
                .thenReturn(Optional.of(avion));

        when(asientoRepository.save(any(Asiento.class)))
                .thenAnswer(invocacion -> {
                    Asiento guardado = invocacion.getArgument(0);
                    guardado.setId(10L);
                    return guardado;
                });

        AsientoResponse resultado = asientoService.crearAsiento(
                1L, 1, "a", ClaseCabina.BUSINESS, true);

        assertThat(resultado).isEqualTo(respuestaEsperada);
        verify(asientoRepository).save(any(Asiento.class));
    }

    @Test
    void crearAsiento_letraMayuscula() {
        when(avionRepository.findById(1L))
                .thenReturn(Optional.of(avion));

        when(asientoRepository.save(any(Asiento.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        AsientoResponse resultado = asientoService.crearAsiento(
                1L, 3, "b", ClaseCabina.ECONOMY, false);

        assertThat(resultado.letra()).isEqualTo("B");
        assertThat(resultado.aeronaveId()).isEqualTo(1L);
    }

    @Test
    void crearAsiento_aeronaveNoExiste() {
        when(avionRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> asientoService.crearAsiento(
                99L, 1, "A", ClaseCabina.PREMIUM_ECONOMY, false))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Aeronave no encontrada: 99");

        verifyNoInteractions(asientoRepository);
    }

    @Test
    void actualizar_sinBoletosCambiaTodosLosDatos() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 15, 12, 0);
        when(reloj.ahora()).thenReturn(ahora);
        when(asientoRepository.findById(10L)).thenReturn(Optional.of(asiento));
        when(asientoRepository.contarBoletos(10L)).thenReturn(0L);
        when(asientoRepository.contarVuelosSinCuposLibres(
                1L, ClaseCabina.BUSINESS, ahora)).thenReturn(0L);
        when(asientoRepository.save(asiento)).thenReturn(asiento);

        AsientoResponse resultado = asientoService.actualizar(
                10L, solicitud(2, "b", ClaseCabina.ECONOMY, false));

        assertThat(resultado).isEqualTo(new AsientoResponse(
                10L, 1L, 2, "B", ClaseCabina.ECONOMY, false));
    }

    @Test
    void actualizar_conBoletosPermiteCambiarSoloPreferente() {
        when(asientoRepository.findById(10L)).thenReturn(Optional.of(asiento));
        when(asientoRepository.save(asiento)).thenReturn(asiento);

        AsientoResponse resultado = asientoService.actualizar(
                10L, solicitud(1, "A", ClaseCabina.BUSINESS, false));

        assertThat(resultado.esPreferente()).isFalse();
        verify(asientoRepository, never()).contarBoletos(10L);
    }

    @Test
    void actualizar_conBoletosRechazaCambiarCodigo() {
        when(asientoRepository.findById(10L)).thenReturn(Optional.of(asiento));
        when(asientoRepository.contarBoletos(10L)).thenReturn(1L);

        assertThatThrownBy(() -> asientoService.actualizar(
                10L, solicitud(2, "A", ClaseCabina.BUSINESS, true)))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("tiene boletos asociados");

        assertThat(asiento.getFila()).isEqualTo(1);
        verify(asientoRepository, never()).save(any());
    }

    @Test
    void actualizar_rechazaAsientoRepetido() {
        when(asientoRepository.findById(10L)).thenReturn(Optional.of(asiento));
        when(asientoRepository.existsByAeronaveIdAndFilaAndLetraAndIdNot(
                1L, 2, "B", 10L)).thenReturn(true);

        assertThatThrownBy(() -> asientoService.actualizar(
                10L, solicitud(2, "b", ClaseCabina.BUSINESS, true)))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("Ya existe el asiento 2B en esta aeronave");

        verify(asientoRepository, never()).save(any());
    }

    @Test
    void actualizar_rechazaCambiarClaseSinCuposLibres() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 15, 12, 0);
        when(reloj.ahora()).thenReturn(ahora);
        when(asientoRepository.findById(10L)).thenReturn(Optional.of(asiento));
        when(asientoRepository.contarVuelosSinCuposLibres(
                1L, ClaseCabina.BUSINESS, ahora)).thenReturn(1L);

        assertThatThrownBy(() -> asientoService.actualizar(
                10L, solicitud(1, "A", ClaseCabina.ECONOMY, true)))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("ya vendieron todos los asientos");

        verify(asientoRepository, never()).save(any());
    }

    @Test
    void actualizar_asientoNoExiste() {
        when(asientoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> asientoService.actualizar(
                99L, solicitud(1, "A", ClaseCabina.BUSINESS, true)))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Asiento no encontrado con ID: 99");
    }

    @Test
    void eliminar_sinBoletosYConCupos() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 15, 12, 0);
        when(reloj.ahora()).thenReturn(ahora);
        when(asientoRepository.findById(10L)).thenReturn(Optional.of(asiento));
        when(asientoRepository.contarBoletos(10L)).thenReturn(0L);
        when(asientoRepository.contarVuelosSinCuposLibres(
                1L, ClaseCabina.BUSINESS, ahora)).thenReturn(0L);

        asientoService.eliminar(10L);

        verify(asientoRepository).delete(asiento);
    }

    @Test
    void eliminar_rechazaAsientoConBoletos() {
        when(asientoRepository.findById(10L)).thenReturn(Optional.of(asiento));
        when(asientoRepository.contarBoletos(10L)).thenReturn(1L);

        assertThatThrownBy(() -> asientoService.eliminar(10L))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("tiene boletos asociados");

        verify(asientoRepository, never()).delete(any());
    }

    @Test
    void eliminar_rechazaSinCuposLibres() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 15, 12, 0);
        when(reloj.ahora()).thenReturn(ahora);
        when(asientoRepository.findById(10L)).thenReturn(Optional.of(asiento));
        when(asientoRepository.contarVuelosSinCuposLibres(
                1L, ClaseCabina.BUSINESS, ahora)).thenReturn(1L);

        assertThatThrownBy(() -> asientoService.eliminar(10L))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("ya vendieron todos los asientos");

        verify(asientoRepository, never()).delete(any());
    }

    @Test
    void eliminar_asientoNoExiste() {
        when(asientoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> asientoService.eliminar(99L))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Asiento no encontrado con ID: 99");
    }

    private AsientoRequest solicitud(
            int fila, String letra, ClaseCabina claseCabina, boolean esPreferente) {
        AsientoRequest solicitud = new AsientoRequest();
        solicitud.setFila(fila);
        solicitud.setLetra(letra);
        solicitud.setClaseCabina(claseCabina);
        solicitud.setEsPreferente(esPreferente);
        return solicitud;
    }
}