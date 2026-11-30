package com.example.compview.util;

import jakarta.persistence.TypedQuery;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Builder για <b>δυναμικό HQL/JPQL</b>.
 *
 * <p>Συσσωρεύει συνθήκες {@code and ...} και τις δεσμεύει ως named parameters.
 * Καμία τιμή δεν συνενώνεται ποτέ μέσα στο query, οπότε τα δυναμικά φίλτρα είναι
 * ασφαλή από injection και γράφονται αποκλειστικά πάνω σε entities/πεδία.</p>
 *
 * <pre>{@code
 * Hql where = new Hql("");
 * where.andIf(roomId, "ri.room.roomId = :roomId", "roomId")
 *      .andIf(like, "lower(c.name) like :like", "like")
 *      .and("ri.totalQuantity < ri.minThreshold");
 * }</pre>
 */
public final class Hql {

    private final StringBuilder text;
    private final Map<String, Object> parameters = new LinkedHashMap<>();

    public Hql(String base) {
        this.text = new StringBuilder(base == null ? "" : base);
    }

    /** Προσθέτει {@code and <condition>} και δεσμεύει το {@code :name} μόνο όταν η τιμή δεν είναι null. */
    public Hql andIf(Object value, String condition, String name) {
        if (value == null) {
            return this;
        }
        return and(condition, name, value);
    }

    public Hql and(String condition, String name, Object value) {
        text.append(" and ").append(condition);
        parameters.put(name, value);
        return this;
    }

    /** Συνθήκη χωρίς parameter (π.χ. σύγκριση δύο πεδίων του ίδιου entity). */
    public Hql and(String condition) {
        text.append(" and ").append(condition);
        return this;
    }

    public boolean hasConditions() {
        return text.length() > 0;
    }

    public String text() {
        return text.toString();
    }

    public Map<String, Object> parameters() {
        return Collections.unmodifiableMap(parameters);
    }

    /** Δεσμεύει όλες τις παραμέτρους στο query. */
    public <T> TypedQuery<T> bind(TypedQuery<T> query) {
        for (Map.Entry<String, Object> entry : parameters.entrySet()) {
            query.setParameter(entry.getKey(), entry.getValue());
        }
        return query;
    }
}
