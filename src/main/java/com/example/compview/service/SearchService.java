package com.example.compview.service;

import com.example.compview.dto.CustomQueryResult;
import com.example.compview.dto.DestructionStat;
import com.example.compview.dto.InventoryFilter;
import com.example.compview.dto.Page;
import com.example.compview.dto.RequestStatusCount;
import com.example.compview.dto.SearchAnalytics;
import com.example.compview.dto.SearchCriteria;
import com.example.compview.model.ActionType;
import com.example.compview.model.ReportRequest;
import com.example.compview.model.RequestStatus;
import com.example.compview.model.RoomInventory;
import com.example.compview.util.HibernateUtil;
import com.example.compview.util.Hql;
import com.example.compview.util.Labels;
import com.example.compview.util.Queries;
import org.hibernate.Session;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Οι πέντε δυναμικές αναζητήσεις (HQL με προαιρετικές συνθήκες) του
 * {@code DynSearchReports}, μαζί με τα γενικά φίλτρα κινήσεων και τα analytics.
 *
 * <ol>
 *   <li>{@link #searchAvailability} — διαθεσιμότητα ανά αίθουσα/κατηγορία/χαμηλό απόθεμα.</li>
 *   <li>{@link #findInterRoomTransfers} — ιστορικό {@code INTER_ROOM_SUPPLY} μεταξύ αιθουσών.</li>
 *   <li>{@link #destructionByRoomAndDate} — καταστροφές {@code DESTRUCTION} ανά αίθουσα/ημερομηνία.</li>
 *   <li>{@link #trackRequests} — αιτήσεις ανά κατάσταση και υπεύθυνο.</li>
 *   <li>{@link #shortageBelowThreshold} — ελλείψεις τμήματος κάτω από {@code minThreshold}.</li>
 * </ol>
 */
public class SearchService {

    /** FROM κοινό για τις αναζητήσεις κινήσεων (μία αίτηση → πολλές γραμμές). */
    private static final String MOVEMENT_FROM =
            " from ReportRequest rr "
                    + "left join rr.items ri "
                    + "left join ri.component c "
                    + "left join rr.sourceRoom src "
                    + "left join rr.targetRoom tgt "
                    + "where 1=1";

    private final InventoryService inventoryService = new InventoryService();

    // ------------------------------------------------------------------
    // #1 Διαθεσιμότητα αποθέματος
    // ------------------------------------------------------------------

    public Page<RoomInventory> searchAvailability(InventoryFilter filter) {
        return inventoryService.search(filter);
    }

    // ------------------------------------------------------------------
    // #2 Ιστορικό μεταφορών μεταξύ αιθουσών
    // ------------------------------------------------------------------

    public List<CustomQueryResult> findInterRoomTransfers(SearchCriteria criteria) {
        SearchCriteria transfersOnly = new SearchCriteria(
                criteria.from(), criteria.to(), criteria.roomId(), criteria.category(),
                ActionType.INTER_ROOM_SUPPLY, criteria.status(), criteria.text(),
                0, 500);
        return searchMovements(transfersOnly).content();
    }

    // ------------------------------------------------------------------
    // #3 Καταστροφές ανά αίθουσα και ημερομηνία
    // ------------------------------------------------------------------

    public List<DestructionStat> destructionByRoomAndDate(SearchCriteria criteria) {
        return HibernateUtil.read(session -> {
            Hql where = new Hql("");
            where.and("rr.actionType = :actionType", "actionType", ActionType.DESTRUCTION);
            where.andIf(startOf(criteria.from()), "rr.createdAt >= :from", "from");
            where.andIf(endOf(criteria.to()), "rr.createdAt < :to", "to");
            where.andIf(criteria.roomId(), "src.roomId = :roomId", "roomId");
            where.andIf(criteria.category(), "c.componentType = :category", "category");
            where.andIf(criteria.status(), "rr.status = :status", "status");

            List<Object[]> rows = Queries.rowsGrouped(session,
                    "select src.roomCode, year(rr.createdAt), month(rr.createdAt), day(rr.createdAt), "
                            + "sum(ri.quantity), count(distinct rr.reportId) "
                            + "from ReportRequest rr "
                            + "join rr.items ri join ri.component c join rr.sourceRoom src where 1=1",
                    where,
                    "src.roomCode, year(rr.createdAt), month(rr.createdAt), day(rr.createdAt)",
                    "src.roomCode, year(rr.createdAt) desc, month(rr.createdAt) desc, day(rr.createdAt) desc");

            List<DestructionStat> stats = new ArrayList<>(rows.size());
            for (Object[] row : rows) {
                LocalDate date = LocalDate.of(
                        Queries.asInt(row[1]), Queries.asInt(row[2]), Queries.asInt(row[3]));
                stats.add(new DestructionStat((String) row[0], date,
                        Queries.asLong(row[4]), Queries.asLong(row[5])));
            }
            return stats;
        });
    }

    // ------------------------------------------------------------------
    // #4 Παρακολούθηση αιτήσεων ανά κατάσταση και υπεύθυνο
    // ------------------------------------------------------------------

    public List<RequestStatusCount> trackRequests(SearchCriteria criteria) {
        return HibernateUtil.read(session -> {
            Hql where = new Hql("");
            where.andIf(startOf(criteria.from()), "rr.createdAt >= :from", "from");
            where.andIf(endOf(criteria.to()), "rr.createdAt < :to", "to");
            where.andIf(criteria.roomId(), "(src.roomId = :roomId or tgt.roomId = :roomId)", "roomId");
            where.andIf(criteria.action(), "rr.actionType = :action", "action");
            where.andIf(criteria.status(), "rr.status = :status", "status");

            List<Object[]> rows = Queries.rowsGrouped(session,
                    "select rr.status, resp.username, count(distinct rr.reportId), "
                            + "coalesce(sum(ri.quantity), 0) "
                            + "from ReportRequest rr "
                            + "left join rr.recipient resp "
                            + "left join rr.items ri "
                            + "left join rr.sourceRoom src "
                            + "left join rr.targetRoom tgt where 1=1",
                    where,
                    "rr.status, resp.username",
                    "rr.status, resp.username");

            List<RequestStatusCount> counts = new ArrayList<>(rows.size());
            for (Object[] row : rows) {
                counts.add(new RequestStatusCount(
                        (RequestStatus) row[0],
                        row[1] == null ? Labels.EMPTY : (String) row[1],
                        Queries.asLong(row[2]),
                        Queries.asLong(row[3])));
            }
            return counts;
        });
    }

    // ------------------------------------------------------------------
    // #5 Ελλείψεις τμήματος κάτω από το minThreshold
    // ------------------------------------------------------------------

    public List<RoomInventory> shortageBelowThreshold(Integer departmentId) {
        return shortageBelowThreshold(departmentId, null);
    }

    public List<RoomInventory> shortageBelowThreshold(Integer departmentId, Integer roomId) {
        Hql where = new Hql("");
        where.andIf(departmentId, "r.department.departmentId = :departmentId", "departmentId");
        where.andIf(roomId, "r.roomId = :roomId", "roomId");
        where.and("ri.totalQuantity < ri.minThreshold");

        return HibernateUtil.read(session -> Queries.list(session,
                "select ri from RoomInventory ri "
                        + "join fetch ri.room r join fetch ri.component c where 1=1",
                RoomInventory.class, where,
                "r.roomCode, ri.totalQuantity asc", 0, 200));
    }

    // ------------------------------------------------------------------
    // Γενική αναζήτηση κινήσεων (πίνακας αποτελεσμάτων)
    // ------------------------------------------------------------------

    public Page<CustomQueryResult> searchMovements(SearchCriteria criteria) {
        int page = Math.max(0, criteria.page());
        int size = Math.max(1, criteria.pageSize());

        return HibernateUtil.read(session -> {
            Hql where = movementConditions(criteria);
            long total = Queries.count(session, "select count(distinct rr)" + MOVEMENT_FROM, where);
            List<Integer> ids = Queries.list(session,
                    "select distinct rr.reportId" + MOVEMENT_FROM,
                    Integer.class, where, "rr.reportId desc", page * size, size);
            if (ids.isEmpty()) {
                return new Page<CustomQueryResult>(List.of(), total, page, size);
            }
            return new Page<>(buildResults(session, ids), total, page, size);
        });
    }

    // ------------------------------------------------------------------
    // Analytics (κάρτες)
    // ------------------------------------------------------------------

    public SearchAnalytics analytics(SearchCriteria criteria) {
        return HibernateUtil.read(session -> {
            long transfers = aggregateQuantity(session, criteria, ActionType.INTER_ROOM_SUPPLY);
            long destruction = aggregateQuantity(session, criteria, ActionType.DESTRUCTION);

            Hql where = new Hql("");
            where.and("rr.status = :status", "status", RequestStatus.APPROVED);
            where.andIf(startOf(criteria.from()), "rr.createdAt >= :from", "from");
            where.andIf(endOf(criteria.to()), "rr.createdAt < :to", "to");
            where.andIf(criteria.roomId(), "(src.roomId = :roomId or tgt.roomId = :roomId)", "roomId");
            long approved = Queries.count(session,
                    "select count(distinct rr) from ReportRequest rr "
                            + "left join rr.sourceRoom src left join rr.targetRoom tgt where 1=1",
                    where);
            return new SearchAnalytics(transfers, destruction, approved);
        });
    }

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    private Hql movementConditions(SearchCriteria criteria) {
        Hql where = new Hql("");
        where.andIf(startOf(criteria.from()), "rr.createdAt >= :from", "from");
        where.andIf(endOf(criteria.to()), "rr.createdAt < :to", "to");
        where.andIf(criteria.roomId(), "(src.roomId = :roomId or tgt.roomId = :roomId)", "roomId");
        where.andIf(criteria.category(), "c.componentType = :category", "category");
        where.andIf(criteria.action(), "rr.actionType = :action", "action");
        where.andIf(criteria.status(), "rr.status = :status", "status");
        String like = ComponentService.normalizeLike(criteria.text());
        where.andIf(like, "(lower(rr.content) like :like or lower(c.componentCode) like :like)", "like");
        return where;
    }

    private List<CustomQueryResult> buildResults(Session session, List<Integer> ids) {
        List<ReportRequest> requests = session.createQuery(
                        "select rr from ReportRequest rr "
                                + "left join fetch rr.sourceRoom "
                                + "left join fetch rr.targetRoom "
                                + "left join fetch rr.requester "
                                + "left join fetch rr.recipient "
                                + "where rr.reportId in :ids order by rr.reportId desc",
                        ReportRequest.class)
                .setParameter("ids", ids)
                .getResultList();

        Map<Integer, Long> quantities = new HashMap<>();
        List<Object[]> sums = session.createQuery(
                        "select ri.reportRequest.reportId, sum(ri.quantity) from RequestItem ri "
                                + "where ri.reportRequest.reportId in :ids "
                                + "group by ri.reportRequest.reportId",
                        Object[].class)
                .setParameter("ids", ids)
                .getResultList();
        for (Object[] row : sums) {
            quantities.put((Integer) row[0], Queries.asLong(row[1]));
        }

        Map<Integer, String> codes = new HashMap<>();
        List<Object[]> lines = session.createQuery(
                        "select ri.reportRequest.reportId, c.componentCode "
                                + "from RequestItem ri join ri.component c "
                                + "where ri.reportRequest.reportId in :ids order by c.componentCode",
                        Object[].class)
                .setParameter("ids", ids)
                .getResultList();
        for (Object[] row : lines) {
            codes.merge((Integer) row[0], (String) row[1], (existing, added) -> existing + ", " + added);
        }

        List<CustomQueryResult> results = new ArrayList<>(requests.size());
        for (ReportRequest request : requests) {
            LocalDateTime createdAt = request.getCreatedAt();
            results.add(new CustomQueryResult(
                    "#" + request.getReportId(),
                    codes.getOrDefault(request.getReportId(), Labels.EMPTY),
                    request.getActionType(),
                    Labels.route(request),
                    request.getStatus(),
                    createdAt == null ? null : createdAt.toLocalDate(),
                    quantities.getOrDefault(request.getReportId(), 0L).intValue()));
        }
        return results;
    }

    private long aggregateQuantity(Session session, SearchCriteria criteria, ActionType action) {
        Hql where = new Hql("");
        where.and("rr.actionType = :actionType", "actionType", action);
        where.andIf(startOf(criteria.from()), "rr.createdAt >= :from", "from");
        where.andIf(endOf(criteria.to()), "rr.createdAt < :to", "to");
        where.andIf(criteria.roomId(), "(src.roomId = :roomId or tgt.roomId = :roomId)", "roomId");

        List<Object[]> rows = Queries.rows(session,
                "select coalesce(sum(ri.quantity), 0) from ReportRequest rr "
                        + "join rr.items ri "
                        + "left join rr.sourceRoom src left join rr.targetRoom tgt where 1=1",
                where, null, null, null);
        return rows.isEmpty() ? 0L : Queries.asLong(rows.get(0)[0]);
    }

    private static LocalDateTime startOf(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    private static LocalDateTime endOf(LocalDate date) {
        return date == null ? null : date.plusDays(1).atStartOfDay();
    }
}
