package com.example.compview.service;

import com.example.compview.dto.Availability;
import com.example.compview.dto.ComponentRow;
import com.example.compview.dto.Page;
import com.example.compview.dto.RoomStock;
import com.example.compview.model.Component;
import com.example.compview.util.AppException;
import com.example.compview.util.HibernateUtil;
import com.example.compview.util.Hql;
import com.example.compview.util.Queries;
import org.hibernate.Session;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Κατάλογος εξαρτημάτων (master table {@code component}) με CRUD και δυναμική
 * αναζήτηση.
 */
public class ComponentService {

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    /**
     * Δυναμική αναζήτηση καταλόγου: κείμενο, κατηγορία και διαθεσιμότητα
     * ({@code exists} / {@code not exists} πάνω στο {@code RoomInventory}).
     */
    public Page<ComponentRow> search(String searchText, String category,
                                     Availability availability, Integer roomId,
                                     int pageIndex, int pageSize) {
        String like = normalizeLike(searchText);
        int page = Math.max(0, pageIndex);

        return HibernateUtil.read(session -> {
            Hql where = new Hql("");
            where.andIf(like, "(lower(c.name) like :like or lower(c.componentCode) like :like)", "like");
            where.andIf(category, "c.componentType = :category", "category");
            if (roomId != null) {
                where.and("exists (select ri.id from RoomInventory ri "
                        + "where ri.component = c and ri.room.roomId = :roomId)", "roomId", roomId);
            }
            if (availability == Availability.IN_STOCK) {
                where.and("exists (select ri.id from RoomInventory ri "
                        + "where ri.component = c" + roomClause(roomId) + " and ri.totalQuantity > 0)");
            } else if (availability == Availability.OUT_OF_STOCK) {
                where.and("not exists (select ri.id from RoomInventory ri "
                        + "where ri.component = c" + roomClause(roomId) + " and ri.totalQuantity > 0)");
            }

            long total = Queries.count(session,
                    "select count(c) from Component c where 1=1", where);
            List<Component> components = Queries.list(session,
                    "select c from Component c where 1=1",
                    Component.class, where, "c.componentCode", page * pageSize, pageSize);

            Map<Integer, long[]> stock = aggregateStock(session, components, roomId);
            List<ComponentRow> rows = new ArrayList<>(components.size());
            for (Component component : components) {
                long[] values = stock.getOrDefault(component.getComponentId(), new long[]{0L, 0L});
                rows.add(new ComponentRow(component, values[0], values[1]));
            }
            return new Page<>(rows, total, page, pageSize);
        });
    }

    private static String roomClause(Integer roomId) {
        return roomId == null ? "" : " and ri.room.roomId = :roomId";
    }

    /** Διακριτές κατηγορίες ({@code component_type}) για τα φίλτρα. */
    public List<String> findCategories() {
        return HibernateUtil.read(session -> session.createQuery(
                        "select distinct c.componentType from Component c "
                                + "where c.componentType is not null order by c.componentType",
                        String.class)
                .getResultList());
    }

    public List<Component> findAllForLookup() {
        return HibernateUtil.read(session -> session.createQuery(
                        "select c from Component c order by c.componentCode", Component.class)
                .getResultList());
    }

    public Component findById(Integer componentId) {
        if (componentId == null) {
            return null;
        }
        return HibernateUtil.read(session -> session.find(Component.class, componentId));
    }

    public long countComponents() {
        return HibernateUtil.read(session ->
                session.createQuery("select count(c) from Component c", Long.class).getSingleResult());
    }

    /** Απόθεμα του εξαρτήματος ανά αίθουσα (πίνακας «Stock by room»). */
    public List<RoomStock> findStockByComponent(Integer componentId, Integer roomId) {
        if (componentId == null) {
            return List.of();
        }
        Hql where = new Hql("");
        where.and("c.componentId = :componentId", "componentId", componentId);
        if (roomId != null) {
            where.and("r.roomId = :roomId", "roomId", roomId);
        }
        return HibernateUtil.read(session -> {
            List<RoomStock> rows = new ArrayList<>();
            List<Object[]> result = Queries.rows(session,
                    "select r.roomId, r.roomCode, r.name, ri.totalQuantity, ri.minThreshold "
                            + "from RoomInventory ri join ri.room r join ri.component c where 1=1",
                    where, "r.roomCode", null, null);
            for (Object[] row : result) {
                rows.add(new RoomStock(
                        (Integer) row[0],
                        (String) row[1],
                        (String) row[2],
                        (Integer) row[3],
                        (Integer) row[4]));
            }
            return rows;
        });
    }

    // ------------------------------------------------------------------
    // CRUD
    // ------------------------------------------------------------------

    public Component create(String code, String name, String description, String componentType) {
        String normalizedCode = requireText(code, "Ο κωδικός εξαρτήματος είναι υποχρεωτικός.");
        String normalizedName = requireText(name, "Το όνομα εξαρτήματος είναι υποχρεωτικό.");
        String normalizedType = normalizeUpper(componentType);

        return HibernateUtil.write(session -> {
            long existing = session.createQuery(
                            "select count(c) from Component c where lower(c.componentCode) = lower(:code)",
                            Long.class)
                    .setParameter("code", normalizedCode)
                    .getSingleResult();
            if (existing > 0) {
                throw new AppException("Υπάρχει ήδη εξάρτημα με κωδικό " + normalizedCode + ".");
            }
            Component component = new Component();
            component.setComponentCode(normalizedCode);
            component.setName(normalizedName);
            component.setDescription(description == null ? null : description.strip());
            component.setComponentType(normalizedType);
            session.persist(component);
            session.flush();
            return component;
        });
    }

    public Component update(Integer componentId, String code, String name,
                            String description, String componentType) {
        String normalizedCode = requireText(code, "Ο κωδικός εξαρτήματος είναι υποχρεωτικός.");
        String normalizedName = requireText(name, "Το όνομα εξαρτήματος είναι υποχρεωτικό.");
        String normalizedType = normalizeUpper(componentType);

        return HibernateUtil.write(session -> {
            Component component = session.find(Component.class, componentId);
            if (component == null) {
                throw new AppException("Το εξάρτημα δεν βρέθηκε.");
            }
            long duplicates = session.createQuery(
                            "select count(c) from Component c "
                                    + "where lower(c.componentCode) = lower(:code) and c.componentId <> :id",
                            Long.class)
                    .setParameter("code", normalizedCode)
                    .setParameter("id", componentId)
                    .getSingleResult();
            if (duplicates > 0) {
                throw new AppException("Υπάρχει ήδη άλλο εξάρτημα με κωδικό " + normalizedCode + ".");
            }
            component.setComponentCode(normalizedCode);
            component.setName(normalizedName);
            component.setDescription(description == null ? null : description.strip());
            component.setComponentType(normalizedType);
            session.flush();
            return component;
        });
    }

    public void delete(Integer componentId) {
        HibernateUtil.runWrite(session -> {
            Component component = session.find(Component.class, componentId);
            if (component == null) {
                throw new AppException("Το εξάρτημα δεν βρέθηκε.");
            }
            long inventoryRows = session.createQuery(
                            "select count(ri) from RoomInventory ri where ri.component.componentId = :id",
                            Long.class)
                    .setParameter("id", componentId)
                    .getSingleResult();
            if (inventoryRows > 0) {
                throw new AppException("Δεν είναι δυνατή η διαγραφή: το εξάρτημα έχει "
                        + inventoryRows + " καταχωρίσεις αποθέματος. Διαγράψτε πρώτα το απόθεμα.");
            }
            long requestLines = session.createQuery(
                            "select count(ri) from RequestItem ri where ri.component.componentId = :id",
                            Long.class)
                    .setParameter("id", componentId)
                    .getSingleResult();
            if (requestLines > 0) {
                throw new AppException("Δεν είναι δυνατή η διαγραφή: το εξάρτημα χρησιμοποιείται σε "
                        + requestLines + " γραμμές αιτήσεων.");
            }
            session.remove(component);
        });
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private Map<Integer, long[]> aggregateStock(Session session, List<Component> components,
                                                Integer roomId) {
        Map<Integer, long[]> result = new HashMap<>();
        if (components.isEmpty()) {
            return result;
        }
        List<Integer> ids = components.stream().map(Component::getComponentId).toList();
        String hql = "select ri.component.componentId, count(distinct ri.room.roomId), "
                + "coalesce(sum(ri.totalQuantity), 0) "
                + "from RoomInventory ri "
                + "where ri.component.componentId in :ids"
                + (roomId == null ? "" : " and ri.room.roomId = :roomId")
                + " group by ri.component.componentId";
        var query = session.createQuery(hql, Object[].class).setParameter("ids", ids);
        if (roomId != null) {
            query.setParameter("roomId", roomId);
        }
        List<Object[]> rows = query.getResultList();
        for (Object[] row : rows) {
            result.put((Integer) row[0], new long[]{
                    ((Number) row[1]).longValue(),
                    ((Number) row[2]).longValue()});
        }
        return result;
    }

    static String normalizeLike(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return "%" + text.strip().toLowerCase(Locale.ROOT) + "%";
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new AppException(message);
        }
        return value.strip();
    }

    private static String normalizeUpper(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.strip().toUpperCase(Locale.ROOT);
    }
}
