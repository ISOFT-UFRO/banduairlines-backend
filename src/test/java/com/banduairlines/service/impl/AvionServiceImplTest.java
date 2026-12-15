package com.banduairlines.service.impl;

import com.banduairlines.dto.admin.ActualizarAvionRequest;
import com.banduairlines.dto.admin.AsientoRequest;
import com.banduairlines.dto.admin.AvionRequest;
import com.banduairlines.dto.admin.AvionResponse;
import com.banduairlines.exception.ConflictoException;
import com.banduairlines.exception.RecursoNoEncontradoException;
import com.banduairlines.model.Asiento;
import com.banduairlines.model.Avion;
import com.banduairlines.model.enums.ClaseCabina;
import com.banduairlines.model.enums.Estado;
import com.banduairlines.repository.AsientoRepository;
import com.banduairlines.repository.AvionRepository;
import com.banduairlines.service.impl.AvionServiceImplTest;
import com.banduairlines.service.tracking.RelojOperacional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AvionServiceImplTest {

    @Mock
    private AvionRepository avionRepository;

    @Mock
    private AsientoRepository asientoRepository;

    @Mock
    private RelojOperacional reloj;

    @InjectMocks
    private AvionServiceImpl avionService;

    private AvionRequest requestDto;
    private Avion avionGuardado;

    @BeforeEach
    void setUp() {
        AsientoRequest asientoDto = new AsientoRequest();
        asientoDto.setFila(1);
        asientoDto.setLetra("a");
        asientoDto.setClaseCabina(ClaseCabina.BUSINESS);
        asientoDto.setEsPreferente(true);

        requestDto = new AvionRequest();
        requestDto.setMatricula("CC-BNA");
        requestDto.setModelo("Airbus A320neo");
        requestDto.setAsientos(List.of(asientoDto));

        avionGuardado = Avion.builder()
                .id(1L)
                .matricula("CC-BNA")
                .modelo("Airbus A320neo")
                .estado(Estado.ACTIVA)
                .build();
    }

    @Test
    @DisplayName("crearAvion debe lanzar ConflictoException cuando la matrícula ya existe")
    void crearAvion_MatriculaDuplicada_LanzaConflictoException() {
        // Arrange
        when(avionRepository.existsByMatricula(requestDto.getMatricula())).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> avionService.crearAvion(requestDto))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("Ya existe una aeronave registrada con la matrícula: CC-BNA");

        verify(avionRepository, never()).save(any());
        verify(asientoRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("obtenerPorId debe retornar el DTO de la aeronave cuando el ID existe")
    void obtenerPorId_Exito() {
        // Arrange
        when(avionRepository.findById(1L)).thenReturn(Optional.of(avionGuardado));
        when(asientoRepository.findByAeronaveId(1L)).thenReturn(Collections.emptyList());

        // Act
        AvionResponse respuesta = avionService.obtenerPorId(1L);

        // Assert
        assertThat(respuesta).isNotNull();
        assertThat(respuesta.getId()).isEqualTo(1L);
        assertThat(respuesta.getMatricula()).isEqualTo("CC-BNA");
        assertThat(respuesta.getTotalAsientos()).isEqualTo(0);

        verify(avionRepository, times(1)).findById(1L);
        verify(asientoRepository, times(1)).findByAeronaveId(1L);
    }

    @Test
    @DisplayName("obtenerPorId debe lanzar RecursoNoEncontradoException cuando el ID no existe")
    void obtenerPorId_NoEncontrado_LanzaRecursoNoEncontradoException() {
        // Arrange
        when(avionRepository.findById(99L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> avionService.obtenerPorId(99L))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("Aeronave no encontrada con ID: 99");

        verify(asientoRepository, never()).findByAeronaveId(anyLong());
    }

    @Test
    @DisplayName("listar debe retornar todas las aeronaves con su estado y total de asientos")
    void listar_RetornaAeronavesConTotalDeAsientos() {
        Avion retirada = Avion.builder()
                .id(2L)
                .matricula("CC-BNB")
                .modelo("Airbus A321")
                .estado(Estado.RETIRADA)
                .build();
        when(avionRepository.findAllByOrderByMatriculaAsc())
                .thenReturn(List.of(avionGuardado, retirada));
        when(avionRepository.contarAsientos(1L)).thenReturn(60L);
        when(avionRepository.contarAsientos(2L)).thenReturn(0L);

        List<AvionResponse> respuesta = avionService.listar();

        assertThat(respuesta).extracting(AvionResponse::getMatricula)
                .containsExactly("CC-BNA", "CC-BNB");
        assertThat(respuesta).extracting(AvionResponse::getEstado)
                .containsExactly(Estado.ACTIVA, Estado.RETIRADA);
        assertThat(respuesta).extracting(AvionResponse::getTotalAsientos)
                .containsExactly(60, 0);
    }

    @Test
    @DisplayName("actualizar debe cambiar matrícula y modelo sin alterar el estado")
    void actualizar_Exito() {
        avionGuardado.setEstado(Estado.MANTENIMIENTO);
        when(avionRepository.findById(1L)).thenReturn(Optional.of(avionGuardado));
        when(avionRepository.existsByMatriculaAndIdNot("CC-NVA", 1L)).thenReturn(false);
        when(avionRepository.save(avionGuardado)).thenReturn(avionGuardado);
        when(avionRepository.contarAsientos(1L)).thenReturn(60L);

        AvionResponse respuesta = avionService.actualizar(
                1L, new ActualizarAvionRequest("CC-NVA", "Airbus A321"));

        assertThat(respuesta.getId()).isEqualTo(1L);
        assertThat(respuesta.getMatricula()).isEqualTo("CC-NVA");
        assertThat(respuesta.getModelo()).isEqualTo("Airbus A321");
        assertThat(respuesta.getEstado()).isEqualTo(Estado.MANTENIMIENTO);
        assertThat(respuesta.getTotalAsientos()).isEqualTo(60);
    }

    @Test
    @DisplayName("actualizar debe lanzar ConflictoException cuando otra aeronave tiene la matrícula")
    void actualizar_MatriculaDeOtraAeronave_LanzaConflictoException() {
        when(avionRepository.findById(1L)).thenReturn(Optional.of(avionGuardado));
        when(avionRepository.existsByMatriculaAndIdNot("CC-BNB", 1L)).thenReturn(true);

        assertThatThrownBy(() -> avionService.actualizar(
                1L, new ActualizarAvionRequest("CC-BNB", "Airbus A321")))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("Ya existe una aeronave registrada con la matrícula: CC-BNB");

        assertThat(avionGuardado.getMatricula()).isEqualTo("CC-BNA");
        verify(avionRepository, never()).save(any());
    }

    @Test
    @DisplayName("actualizar debe lanzar RecursoNoEncontradoException cuando el ID no existe")
    void actualizar_NoEncontrado_LanzaRecursoNoEncontradoException() {
        when(avionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> avionService.actualizar(
                99L, new ActualizarAvionRequest("CC-NVA", "Airbus A321")))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("Aeronave no encontrada con ID: 99");

        verify(avionRepository, never()).save(any());
    }

    @Test
    @DisplayName("cambiarEstado debe dejar en MANTENIMIENTO la aeronave sin vuelos pendientes")
    void cambiarEstado_DesactivarSinVuelosPendientes() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 15, 12, 0);
        when(reloj.ahora()).thenReturn(ahora);
        when(avionRepository.findById(1L)).thenReturn(Optional.of(avionGuardado));
        when(avionRepository.contarVuelosPendientes(1L, ahora)).thenReturn(0L);
        when(avionRepository.save(avionGuardado)).thenReturn(avionGuardado);
        when(avionRepository.contarAsientos(1L)).thenReturn(60L);

        AvionResponse respuesta = avionService.cambiarEstado(1L, false);

        assertThat(respuesta.getEstado()).isEqualTo(Estado.MANTENIMIENTO);
        assertThat(respuesta.getTotalAsientos()).isEqualTo(60);
    }

    @Test
    @DisplayName("cambiarEstado debe lanzar ConflictoException al desactivar con vuelos pendientes")
    void cambiarEstado_DesactivarConVuelosPendientes_LanzaConflictoException() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 15, 12, 0);
        when(reloj.ahora()).thenReturn(ahora);
        when(avionRepository.findById(1L)).thenReturn(Optional.of(avionGuardado));
        when(avionRepository.contarVuelosPendientes(1L, ahora)).thenReturn(1L);

        assertThatThrownBy(() -> avionService.cambiarEstado(1L, false))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("tiene vuelos pendientes");

        assertThat(avionGuardado.getEstado()).isEqualTo(Estado.ACTIVA);
        verify(avionRepository, never()).save(any());
    }

    @Test
    @DisplayName("cambiarEstado debe activar la aeronave sin revisar sus vuelos")
    void cambiarEstado_Activar() {
        avionGuardado.setEstado(Estado.MANTENIMIENTO);
        when(avionRepository.findById(1L)).thenReturn(Optional.of(avionGuardado));
        when(avionRepository.save(avionGuardado)).thenReturn(avionGuardado);

        AvionResponse respuesta = avionService.cambiarEstado(1L, true);

        assertThat(respuesta.getEstado()).isEqualTo(Estado.ACTIVA);
        verify(avionRepository, never()).contarVuelosPendientes(anyLong(), any());
    }

    @Test
    @DisplayName("cambiarEstado debe lanzar RecursoNoEncontradoException cuando el ID no existe")
    void cambiarEstado_NoEncontrado_LanzaRecursoNoEncontradoException() {
        when(avionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> avionService.cambiarEstado(99L, false))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("Aeronave no encontrada con ID: 99");

        verify(avionRepository, never()).save(any());
    }

    @Test
    @DisplayName("eliminar debe borrar la aeronave junto con sus asientos")
    void eliminar_Exito() {
        List<Asiento> asientos = List.of(Asiento.builder().id(10L).aeronave(avionGuardado).build());
        when(avionRepository.findById(1L)).thenReturn(Optional.of(avionGuardado));
        when(avionRepository.contarVuelos(1L)).thenReturn(0L);
        when(avionRepository.contarBoletos(1L)).thenReturn(0L);
        when(asientoRepository.findByAeronaveId(1L)).thenReturn(asientos);

        avionService.eliminar(1L);

        verify(asientoRepository).deleteAll(asientos);
        verify(avionRepository).delete(avionGuardado);
    }

    @Test
    @DisplayName("eliminar debe lanzar ConflictoException cuando la aeronave tiene vuelos")
    void eliminar_ConVuelos_LanzaConflictoException() {
        when(avionRepository.findById(1L)).thenReturn(Optional.of(avionGuardado));
        when(avionRepository.contarVuelos(1L)).thenReturn(1L);

        assertThatThrownBy(() -> avionService.eliminar(1L))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("tiene vuelos o boletos asociados");

        verify(asientoRepository, never()).deleteAll(any());
        verify(avionRepository, never()).delete(any());
    }

    @Test
    @DisplayName("eliminar debe lanzar ConflictoException cuando sus asientos tienen boletos")
    void eliminar_ConBoletos_LanzaConflictoException() {
        when(avionRepository.findById(1L)).thenReturn(Optional.of(avionGuardado));
        when(avionRepository.contarVuelos(1L)).thenReturn(0L);
        when(avionRepository.contarBoletos(1L)).thenReturn(1L);

        assertThatThrownBy(() -> avionService.eliminar(1L))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("tiene vuelos o boletos asociados");

        verify(asientoRepository, never()).deleteAll(any());
        verify(avionRepository, never()).delete(any());
    }

    @Test
    @DisplayName("eliminar debe lanzar RecursoNoEncontradoException cuando el ID no existe")
    void eliminar_NoEncontrado_LanzaRecursoNoEncontradoException() {
        when(avionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> avionService.eliminar(99L))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("Aeronave no encontrada con ID: 99");

        verify(avionRepository, never()).delete(any());
    }
}