package com.banduairlines.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.banduairlines.dto.reportes.FiltroEstadisticasRequest;
import com.banduairlines.model.Aeropuerto;
import com.banduairlines.model.Boleto;
import com.banduairlines.model.BoletoExtra;
import com.banduairlines.model.PackTarifario;
import com.banduairlines.model.Pago;
import com.banduairlines.model.Pasajero;
import com.banduairlines.model.Reserva;
import com.banduairlines.model.Ruta;
import com.banduairlines.model.TarifaVuelo;
import com.banduairlines.model.Vuelo;
import com.banduairlines.model.enums.EstadoPago;
import com.banduairlines.model.enums.EstadoReserva;
import com.banduairlines.model.enums.TipoPasajero;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

@Repository
public class ReporteFiltrosRepository {

    @PersistenceContext
    private EntityManager em;

    public Long contarVentas(FiltroEstadisticasRequest filtro, LocalDateTime inicio, LocalDateTime fin) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        Root<Boleto> b = cq.from(Boleto.class);
        Join<Boleto, Reserva> r = b.join("reserva");
        Join<Boleto, Vuelo> v = b.join("vueloId");
        Join<Vuelo, Ruta> ru = v.join("ruta");
        Join<Boleto, TarifaVuelo> tv = b.join("tarifaVueloId");
        Join<Boleto, Pasajero> ps = b.join("pasajeroId");

        List<Predicate> preds = predicadosBoleto(cb, cq, r, v, ru, tv, ps, filtro, inicio, fin, true);
        cq.select(cb.countDistinct(b.get("id"))).where(preds.toArray(Predicate[]::new));
        return em.createQuery(cq).getSingleResult();
    }

    public BigDecimal sumarIngresosPagados(FiltroEstadisticasRequest filtro, LocalDateTime inicio, LocalDateTime fin) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<BigDecimal> cq = cb.createQuery(BigDecimal.class);
        Root<Pago> p = cq.from(Pago.class);
        Join<Pago, Reserva> r = p.join("reserva");

        List<Predicate> preds = predicadosPago(cb, cq, p, r, filtro, inicio, fin);
        preds.add(cb.equal(p.get("estado"), EstadoPago.PAGADO));

        cq.select(cb.coalesce(cb.sum(p.get("monto")), BigDecimal.ZERO))
                .where(preds.toArray(Predicate[]::new));
        return em.createQuery(cq).getSingleResult();
    }

    public List<Object[]> ventasPorFecha(FiltroEstadisticasRequest filtro, LocalDateTime inicio, LocalDateTime fin) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
        Root<Boleto> b = cq.from(Boleto.class);
        Join<Boleto, Reserva> r = b.join("reserva");
        Join<Boleto, Vuelo> v = b.join("vueloId");
        Join<Vuelo, Ruta> ru = v.join("ruta");
        Join<Boleto, TarifaVuelo> tv = b.join("tarifaVueloId");
        Join<Boleto, Pasajero> ps = b.join("pasajeroId");

        List<Predicate> preds = predicadosBoleto(cb, cq, r, v, ru, tv, ps, filtro, inicio, fin, true);
        cq.multiselect(r.get("createdAt"), cb.countDistinct(b.get("id")))
                .where(preds.toArray(Predicate[]::new))
                .groupBy(r.get("createdAt"))
                .orderBy(cb.asc(r.get("createdAt")));
        return em.createQuery(cq).getResultList();
    }

    public List<Object[]> ingresosPorFecha(FiltroEstadisticasRequest filtro, LocalDateTime inicio, LocalDateTime fin) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
        Root<Pago> p = cq.from(Pago.class);
        Join<Pago, Reserva> r = p.join("reserva");

        Expression<LocalDateTime> fechaEfectiva = cb.coalesce(p.get("fechaPago"), p.get("createdAt"));
        List<Predicate> preds = predicadosPago(cb, cq, p, r, filtro, inicio, fin);
        preds.add(cb.equal(p.get("estado"), EstadoPago.PAGADO));

        cq.multiselect(fechaEfectiva, cb.coalesce(cb.sum(p.get("monto")), BigDecimal.ZERO))
                .where(preds.toArray(Predicate[]::new))
                .groupBy(fechaEfectiva)
                .orderBy(cb.asc(fechaEfectiva));
        return em.createQuery(cq).getResultList();
    }

    public Long contarAsientosOcupados(FiltroEstadisticasRequest filtro, LocalDateTime inicio, LocalDateTime fin) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        Root<Boleto> b = cq.from(Boleto.class);
        Join<Boleto, Reserva> r = b.join("reserva");
        Join<Boleto, Vuelo> v = b.join("vueloId");
        Join<Vuelo, Ruta> ru = v.join("ruta");
        Join<Boleto, TarifaVuelo> tv = b.join("tarifaVueloId");
        Join<Boleto, Pasajero> ps = b.join("pasajeroId");

        List<Predicate> preds = predicadosBoleto(cb, cq, r, v, ru, tv, ps, filtro, inicio, fin, false);
        preds.add(cb.equal(r.get("estado"), EstadoReserva.CONFIRMADA));
        preds.add(cb.notEqual(ps.get("tipo"), TipoPasajero.BEBE));

        cq.select(cb.countDistinct(b.get("id"))).where(preds.toArray(Predicate[]::new));
        return em.createQuery(cq).getSingleResult();
    }

    public List<Object[]> rankingRutas(FiltroEstadisticasRequest filtro, LocalDateTime inicio, LocalDateTime fin) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
        Root<Boleto> b = cq.from(Boleto.class);
        Join<Boleto, Reserva> r = b.join("reserva");
        Join<Boleto, Vuelo> v = b.join("vueloId");
        Join<Vuelo, Ruta> ru = v.join("ruta");
        Join<Ruta, Aeropuerto> ori = ru.join("origen");
        Join<Ruta, Aeropuerto> des = ru.join("destino");
        Join<Boleto, TarifaVuelo> tv = b.join("tarifaVueloId");
        Join<Boleto, Pasajero> ps = b.join("pasajeroId");

        List<Predicate> preds = predicadosBoleto(cb, cq, r, v, ru, tv, ps, filtro, inicio, fin, true);
        Expression<Long> conteo = cb.countDistinct(b.get("id"));
        cq.multiselect(
                        ru.get("id"),
                        ori.get("codigoIata"),
                        ori.get("nombre"),
                        des.get("codigoIata"),
                        des.get("nombre"),
                        conteo)
                .where(preds.toArray(Predicate[]::new))
                .groupBy(ru.get("id"), ori.get("codigoIata"), ori.get("nombre"), des.get("codigoIata"), des.get("nombre"))
                .orderBy(cb.desc(conteo));
        return em.createQuery(cq).getResultList();
    }

    public List<Object[]> estadosReserva(FiltroEstadisticasRequest filtro, LocalDateTime inicio, LocalDateTime fin) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
        Root<Reserva> r = cq.from(Reserva.class);

        List<Predicate> preds = new ArrayList<>();
        if (inicio != null) {
            preds.add(cb.greaterThanOrEqualTo(r.get("createdAt"), inicio));
        }
        if (fin != null) {
            preds.add(cb.lessThan(r.get("createdAt"), fin));
        }
        if (filtro.estadoReserva() != null) {
            preds.add(cb.equal(r.get("estado"), filtro.estadoReserva()));
        }
        if (filtro.estadoPago() != null) {
            Subquery<Long> sqPago = cq.subquery(Long.class);
            Root<Pago> p = sqPago.from(Pago.class);
            sqPago.select(p.get("id")).where(
                    cb.equal(p.get("reserva"), r),
                    cb.equal(p.get("estado"), filtro.estadoPago()));
            preds.add(cb.exists(sqPago));
        }
        if (tieneFiltroBoleto(filtro)) {
            preds.add(cb.exists(subqueryBoletoDeReserva(cb, cq, r, filtro)));
        }

        cq.multiselect(
                        r.get("estado"),
                        cb.countDistinct(r.get("id")),
                        cb.coalesce(cb.sum(r.get("total")), BigDecimal.ZERO))
                .where(preds.toArray(Predicate[]::new))
                .groupBy(r.get("estado"))
                .orderBy(cb.asc(r.get("estado")));
        return em.createQuery(cq).getResultList();
    }

    public List<Object[]> estadosPago(FiltroEstadisticasRequest filtro, LocalDateTime inicio, LocalDateTime fin) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
        Root<Pago> p = cq.from(Pago.class);
        Join<Pago, Reserva> r = p.join("reserva");

        List<Predicate> preds = predicadosPago(cb, cq, p, r, filtro, inicio, fin);

        cq.multiselect(
                        p.get("estado"),
                        cb.countDistinct(p.get("id")),
                        cb.coalesce(cb.sum(p.get("monto")), BigDecimal.ZERO))
                .where(preds.toArray(Predicate[]::new))
                .groupBy(p.get("estado"))
                .orderBy(cb.asc(p.get("estado")));
        return em.createQuery(cq).getResultList();
    }

    public List<Object[]> pasajerosPorTipo(FiltroEstadisticasRequest filtro, LocalDateTime inicio, LocalDateTime fin) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
        Root<Boleto> b = cq.from(Boleto.class);
        Join<Boleto, Reserva> r = b.join("reserva");
        Join<Boleto, Vuelo> v = b.join("vueloId");
        Join<Vuelo, Ruta> ru = v.join("ruta");
        Join<Boleto, TarifaVuelo> tv = b.join("tarifaVueloId");
        Join<Boleto, Pasajero> ps = b.join("pasajeroId");

        List<Predicate> preds = predicadosBoleto(cb, cq, r, v, ru, tv, ps, filtro, inicio, fin, true);
        cq.multiselect(ps.get("tipo"), cb.countDistinct(ps.get("id")))
                .where(preds.toArray(Predicate[]::new))
                .groupBy(ps.get("tipo"))
                .orderBy(cb.asc(ps.get("tipo")));
        return em.createQuery(cq).getResultList();
    }

    public List<Object[]> tarifasPorPackYClase(FiltroEstadisticasRequest filtro, LocalDateTime inicio, LocalDateTime fin) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
        Root<Boleto> b = cq.from(Boleto.class);
        Join<Boleto, Reserva> r = b.join("reserva");
        Join<Boleto, Vuelo> v = b.join("vueloId");
        Join<Vuelo, Ruta> ru = v.join("ruta");
        Join<Boleto, TarifaVuelo> tv = b.join("tarifaVueloId");
        Join<TarifaVuelo, PackTarifario> pk = tv.join("pack");
        Join<Boleto, Pasajero> ps = b.join("pasajeroId");

        List<Predicate> preds = predicadosBoleto(cb, cq, r, v, ru, tv, ps, filtro, inicio, fin, true);
        cq.multiselect(
                        pk.get("id"),
                        pk.get("nombre"),
                        tv.get("claseCabina"),
                        cb.countDistinct(b.get("id")),
                        cb.coalesce(cb.sum(b.get("precioTarifa")), BigDecimal.ZERO))
                .where(preds.toArray(Predicate[]::new))
                .groupBy(pk.get("id"), pk.get("nombre"), tv.get("claseCabina"))
                .orderBy(cb.asc(pk.get("nombre")), cb.asc(tv.get("claseCabina")));
        return em.createQuery(cq).getResultList();
    }

    public List<Object[]> ingresosExtrasPorTarifa(FiltroEstadisticasRequest filtro, LocalDateTime inicio, LocalDateTime fin) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
        Root<BoletoExtra> be = cq.from(BoletoExtra.class);
        Join<BoletoExtra, Boleto> b = be.join("boleto");
        Join<Boleto, Reserva> r = b.join("reserva");
        Join<Boleto, Vuelo> v = b.join("vueloId");
        Join<Vuelo, Ruta> ru = v.join("ruta");
        Join<Boleto, TarifaVuelo> tv = b.join("tarifaVueloId");
        Join<Boleto, Pasajero> ps = b.join("pasajeroId");

        List<Predicate> preds = predicadosBoleto(cb, cq, r, v, ru, tv, ps, filtro, inicio, fin, true);
        Expression<BigDecimal> subtotalExtra = cb.prod(
                be.<BigDecimal>get("precioUnitario"),
                cb.toBigDecimal(be.<Integer>get("cantidad")));

        cq.multiselect(
                        tv.get("pack").get("id"),
                        tv.get("claseCabina"),
                        cb.coalesce(cb.sum(subtotalExtra), BigDecimal.ZERO))
                .where(preds.toArray(Predicate[]::new))
                .groupBy(tv.get("pack").get("id"), tv.get("claseCabina"));
        return em.createQuery(cq).getResultList();
    }

    private List<Predicate> predicadosBoleto(
            CriteriaBuilder cb,
            CriteriaQuery<?> cq,
            Join<?, Reserva> r,
            Join<?, Vuelo> v,
            Join<?, Ruta> ru,
            Join<?, TarifaVuelo> tv,
            Join<?, Pasajero> ps,
            FiltroEstadisticasRequest filtro,
            LocalDateTime inicio,
            LocalDateTime fin,
            boolean filtrarPorReservaFecha) {

        List<Predicate> preds = new ArrayList<>();
        Expression<LocalDateTime> campoFecha = filtrarPorReservaFecha
                ? r.get("createdAt")
                : v.get("salidaProgramada");

        if (inicio != null) {
            preds.add(cb.greaterThanOrEqualTo(campoFecha, inicio));
        }
        if (fin != null) {
            preds.add(cb.lessThan(campoFecha, fin));
        }
        if (filtro.rutaId() != null) {
            preds.add(cb.equal(ru.get("id"), filtro.rutaId()));
        }
        if (filtro.origenIata() != null) {
            preds.add(cb.equal(cb.upper(ru.join("origen").get("codigoIata")), filtro.origenIata()));
        }
        if (filtro.destinoIata() != null) {
            preds.add(cb.equal(cb.upper(ru.join("destino").get("codigoIata")), filtro.destinoIata()));
        }
        if (filtro.estadoReserva() != null) {
            preds.add(cb.equal(r.get("estado"), filtro.estadoReserva()));
        }
        if (filtro.tipoPasajero() != null) {
            preds.add(cb.equal(ps.get("tipo"), filtro.tipoPasajero()));
        }
        if (filtro.packTarifarioId() != null) {
            preds.add(cb.equal(tv.get("pack").get("id"), filtro.packTarifarioId()));
        }
        if (filtro.claseCabina() != null) {
            preds.add(cb.equal(tv.get("claseCabina"), filtro.claseCabina()));
        }
        if (filtro.estadoPago() != null) {
            Subquery<Long> sq = cq.subquery(Long.class);
            Root<Pago> p = sq.from(Pago.class);
            sq.select(p.get("id")).where(
                    cb.equal(p.get("reserva"), r),
                    cb.equal(p.get("estado"), filtro.estadoPago()));
            preds.add(cb.exists(sq));
        }
        return preds;
    }

    private List<Predicate> predicadosPago(
            CriteriaBuilder cb,
            CriteriaQuery<?> cq,
            Root<Pago> p,
            Join<Pago, Reserva> r,
            FiltroEstadisticasRequest filtro,
            LocalDateTime inicio,
            LocalDateTime fin) {

        List<Predicate> preds = new ArrayList<>();
        Expression<LocalDateTime> fechaEfectiva = cb.coalesce(p.get("fechaPago"), p.get("createdAt"));

        if (inicio != null) {
            preds.add(cb.greaterThanOrEqualTo(fechaEfectiva, inicio));
        }
        if (fin != null) {
            preds.add(cb.lessThan(fechaEfectiva, fin));
        }
        if (filtro.estadoReserva() != null) {
            preds.add(cb.equal(r.get("estado"), filtro.estadoReserva()));
        }
        if (filtro.estadoPago() != null) {
            preds.add(cb.equal(p.get("estado"), filtro.estadoPago()));
        }
        if (tieneFiltroBoleto(filtro)) {
            preds.add(cb.exists(subqueryBoletoDeReserva(cb, cq, r, filtro)));
        }
        return preds;
    }

    private boolean tieneFiltroBoleto(FiltroEstadisticasRequest filtro) {
        return filtro.rutaId() != null
                || filtro.origenIata() != null
                || filtro.destinoIata() != null
                || filtro.tipoPasajero() != null
                || filtro.packTarifarioId() != null
                || filtro.claseCabina() != null;
    }

    private Subquery<Long> subqueryBoletoDeReserva(
            CriteriaBuilder cb,
            CriteriaQuery<?> cq,
            Join<?, Reserva> r,
            FiltroEstadisticasRequest filtro) {
        return subqueryBoletoDeReserva(cb, cq, (Expression<Reserva>) r, filtro);
    }

    private Subquery<Long> subqueryBoletoDeReserva(
            CriteriaBuilder cb,
            CriteriaQuery<?> cq,
            Expression<Reserva> r,
            FiltroEstadisticasRequest filtro) {

        Subquery<Long> sq = cq.subquery(Long.class);
        Root<Boleto> b = sq.from(Boleto.class);
        Join<Boleto, Vuelo> v = b.join("vueloId");
        Join<Vuelo, Ruta> ru = v.join("ruta");
        Join<Boleto, TarifaVuelo> tv = b.join("tarifaVueloId");
        Join<Boleto, Pasajero> ps = b.join("pasajeroId");

        List<Predicate> preds = new ArrayList<>();
        preds.add(cb.equal(b.get("reserva"), r));

        if (filtro.rutaId() != null) {
            preds.add(cb.equal(ru.get("id"), filtro.rutaId()));
        }
        if (filtro.origenIata() != null) {
            preds.add(cb.equal(cb.upper(ru.join("origen").get("codigoIata")), filtro.origenIata()));
        }
        if (filtro.destinoIata() != null) {
            preds.add(cb.equal(cb.upper(ru.join("destino").get("codigoIata")), filtro.destinoIata()));
        }
        if (filtro.tipoPasajero() != null) {
            preds.add(cb.equal(ps.get("tipo"), filtro.tipoPasajero()));
        }
        if (filtro.packTarifarioId() != null) {
            preds.add(cb.equal(tv.get("pack").get("id"), filtro.packTarifarioId()));
        }
        if (filtro.claseCabina() != null) {
            preds.add(cb.equal(tv.get("claseCabina"), filtro.claseCabina()));
        }

        sq.select(b.get("id")).where(preds.toArray(Predicate[]::new));
        return sq;
    }
}
