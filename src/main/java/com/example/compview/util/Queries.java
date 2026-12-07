package com.example.compview.util;

import jakarta.persistence.TypedQuery;
import org.hibernate.Session;

import java.util.List;

/**
 * Μικροί βοηθοί εκτέλεσης HQL πάνω σε {@link Session}, ώστε τα services να μην
 * επαναλαμβάνουν binding/pagination.
 */
public final class Queries {

    private Queries() {
    }

    public static <T> List<T> list(Session session, String hql, Class<T> type,
                                   Hql where, String orderBy) {
        return list(session, hql, type, where, orderBy, null, null);
    }

    public static <T> List<T> list(Session session, String hql, Class<T> type,
                                   Hql where, String orderBy, Integer first, Integer max) {
        TypedQuery<T> query = session.createQuery(compose(hql, where, orderBy), type);
        if (where != null) {
            where.bind(query);
        }
        if (first != null) {
            query.setFirstResult(first);
        }
        if (max != null) {
            query.setMaxResults(max);
        }
        return query.getResultList();
    }

    public static <T> List<T> list(Session session, String hql, Class<T> type) {
        return list(session, hql, type, null, null);
    }

    public static <T> T first(Session session, String hql, Class<T> type, Hql where) {
        return first(session, hql, type, where, null);
    }

    public static <T> T first(Session session, String hql, Class<T> type, Hql where,
                              String orderBy) {
        List<T> rows = list(session, hql, type, where, orderBy, 0, 1);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public static long count(Session session, String hql, Hql where) {
        TypedQuery<Long> query = session.createQuery(compose(hql, where, null), Long.class);
        if (where != null) {
            where.bind(query);
        }
        Long value = query.getSingleResult();
        return value == null ? 0L : value;
    }

    public static List<Object[]> rows(Session session, String hql, Hql where,
                                      String orderBy, Integer first, Integer max) {
        TypedQuery<Object[]> query = session.createQuery(compose(hql, where, orderBy), Object[].class);
        if (where != null) {
            where.bind(query);
        }
        if (first != null) {
            query.setFirstResult(first);
        }
        if (max != null) {
            query.setMaxResults(max);
        }
        return query.getResultList();
    }

    /**
     * Εκτέλεση {@code group by} query: οι συνθήκες του {@link Hql} μπαίνουν πριν το
     * {@code group by}, όπως απαιτεί η HQL.
     */
    public static List<Object[]> rowsGrouped(Session session, String base, Hql where,
                                             String groupBy, String orderBy) {
        StringBuilder hql = new StringBuilder(base);
        if (where != null) {
            hql.append(where.text());
        }
        if (groupBy != null && !groupBy.isBlank()) {
            hql.append(" group by ").append(groupBy);
        }
        if (orderBy != null && !orderBy.isBlank()) {
            hql.append(" order by ").append(orderBy);
        }
        TypedQuery<Object[]> query = session.createQuery(hql.toString(), Object[].class);
        if (where != null) {
            where.bind(query);
        }
        return query.getResultList();
    }

    /** Ασφαλής μετατροπή αθροίσματος/πλήθους (μπορεί να είναι Integer, Long ή BigDecimal). */
    public static long asLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    public static int asInt(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }

    private static String compose(String hql, Hql where, String orderBy) {
        StringBuilder sql = new StringBuilder(hql);
        if (where != null) {
            sql.append(where.text());
        }
        if (orderBy != null && !orderBy.isBlank()) {
            sql.append(" order by ").append(orderBy);
        }
        return sql.toString();
    }
}
