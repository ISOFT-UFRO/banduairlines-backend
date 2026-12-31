package com.banduairlines.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.banduairlines.model.Asiento;
import com.banduairlines.model.Extra;
import com.banduairlines.model.PackTarifario;
import com.banduairlines.model.TarifaVuelo;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.enums.ClaseCabina;
import com.banduairlines.model.enums.EstadoReserva;
import com.banduairlines.model.enums.TipoExtra;

import jakarta.persistence.LockModeType;

/**
 * Consultas de RESERVA sobre el catálogo de ADMIN y BÚSQUEDA (vuelos, tarifas, packs, asientos y extras) y
 * sobre las compras vencidas. Vive aparte para no modificar los repositorios que comparten otros módulos.
 * Solo lectura, salvo registrarUsoPromocion.
 */
public interface CatalogoReservaRepository extends Repository<Vuelo, Long> {

    /** Bloquea la fila del vuelo hasta el fin de la transacción (SELECT ... FOR UPDATE). No lo modifica. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vuelo v where v.id = :id")
    Optional<Vuelo> bloquearVuelo(@Param("id") Long id);

    @Query("select p from PackTarifario p where lower(p.nombre) = lower(:nombre)")
    Optional<PackTarifario> buscarPackPorNombre(@Param("nombre") String nombre);

    @Query("select t from TarifaVuelo t where t.vuelo.id = :vueloId and t.claseCabina = :cabina and t.pack.id = :packId")
    Optional<TarifaVuelo> buscarTarifa(@Param("vueloId") Long vueloId,
                                       @Param("cabina") ClaseCabina cabina,
                                       @Param("packId") Long packId);

    @Query("select count(a) from Asiento a where a.aeronave.id = :aeronaveId and a.claseCabina = :cabina")
    long contarAsientos(@Param("aeronaveId") Long aeronaveId, @Param("cabina") ClaseCabina cabina);

    @Query("select a from Asiento a where a.aeronave.id = :aeronaveId order by a.fila, a.letra")
    List<Asiento> asientosDeAeronave(@Param("aeronaveId") Long aeronaveId);

    @Query("select e from Extra e where e.tipo = :tipo and e.activo = true order by e.id")
    List<Extra> extrasActivos(@Param("tipo") TipoExtra tipo);

    /**
     * Ids de las compras abiertas cuyo bloqueo venció. Devuelve ids y no entidades a propósito: quien las cancele
     * debe leer cada reserva recién al bloquearla (findByIdForUpdate), con su estado de ese momento.
     */
    @Query("select r.id from Reserva r where r.estado in :abiertas and r.expiraEn < :limite order by r.id")
    List<Long> idsReservasVencidas(@Param("abiertas") Collection<EstadoReserva> abiertas,
                                   @Param("limite") LocalDateTime limite);

    /**
     * Suma un uso al código promocional. La suma la hace la base de datos, así dos pagos simultáneos con el mismo
     * código no se pisan entre sí.
     */
    @Modifying
    @Query("update Promocion p set p.usosActuales = p.usosActuales + 1 where p.id = :id")
    int registrarUsoPromocion(@Param("id") Long id);
}
