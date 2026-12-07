package com.example.compview.service;

import com.example.compview.dto.DashboardStats;
import com.example.compview.dto.RoomStock;
import com.example.compview.dto.StockMovement;
import com.example.compview.model.ReportRequest;
import com.example.compview.model.RequestStatus;
import com.example.compview.model.RoomInventory;
import com.example.compview.util.HibernateUtil;
import com.example.compview.util.Hql;
import com.example.compview.util.Labels;
import com.example.compview.util.Queries;
import org.hibernate.Session;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Δεδομένα του Dashboard: KPIs, κατανομή αποθέματος ανά αίθουσα, αιτήματα που
 * χρειάζονται προσοχή, πρόσφατες κινήσεις και watchlist χαμηλού αποθέματος.
 */
public class DashboardService {

    private final InventoryService inventoryService = new InventoryService();
    private final RequestService requestService = new RequestService();

    public DashboardStats stats(Integer roomId, Integer requestRoomId) {
        Hql inventoryWhere = new Hql("");
        inventoryWhere.andIf(roomId, "ri.room.roomId = :roomId", "roomId");

        return HibernateUtil.read(session -> {
            long totalComponents = roomId == null
                    ? session.createQuery("select count(c) from Component c", Long.class)
                            .getSingleResult()
                    : session.createQuery(
                                    "select count(distinct ri.component.componentId) "
                                            + "from RoomInventory ri where ri.room.roomId = :roomId",
                                    Long.class)
                            .setParameter("roomId", roomId)
                            .getSingleResult();
            long totalLabs = roomId == null
                    ? session.createQuery("select count(r) from Room r", Long.class)
                            .getSingleResult()
                    : session.createQuery(
                                    "select count(r) from Room r where r.roomId = :roomId",
                                    Long.class)
                            .setParameter("roomId", roomId)
                            .getSingleResult();
            long pending = requestRoomId == null
                    ? session.createQuery(
                                    "select count(rr) from ReportRequest rr where rr.status = :status",
                                    Long.class)
                            .setParameter("status", RequestStatus.PENDING)
                            .getSingleResult()
                    : session.createQuery(
                                    "select count(distinct rr) from ReportRequest rr "
                                            + "left join rr.sourceRoom src "
                                            + "left join rr.targetRoom tgt "
                                            + "where rr.status = :status "
                                            + "and (src.roomId = :roomId or tgt.roomId = :roomId)",
                                    Long.class)
                            .setParameter("status", RequestStatus.PENDING)
                            .setParameter("roomId", requestRoomId)
                            .getSingleResult();

            long totalUnits = 0L;
            long lowStock = 0L;
            List<Object[]> totals = Queries.rows(session,
                    "select coalesce(sum(ri.totalQuantity), 0), "
                            + "coalesce(sum(case when ri.totalQuantity < ri.minThreshold then 1 else 0 end), 0) "
                            + "from RoomInventory ri where 1=1",
                    inventoryWhere, null, null, null);
            if (!totals.isEmpty()) {
                totalUnits = Queries.asLong(totals.get(0)[0]);
                lowStock = Queries.asLong(totals.get(0)[1]);
            }

            return new DashboardStats(totalComponents, totalUnits, pending, lowStock,
                    totalLabs, distribution(session, inventoryWhere));
        });
    }

    /** Πρόσφατες κινήσεις ({@code StockMovement}) για τον πίνακα του Dashboard. */
    public List<StockMovement> recentMovements(int limit, Integer roomId) {
        int max = Math.max(1, limit);
        Hql where = new Hql("");
        if (roomId != null) {
            where.and("rr.reportId in ("
                    + "select rr2.reportId from ReportRequest rr2 "
                    + "left join rr2.sourceRoom src "
                    + "left join rr2.targetRoom tgt "
                    + "where src.roomId = :roomId or tgt.roomId = :roomId)",
                    "roomId", roomId);
        }
        return HibernateUtil.read(session -> {
            List<ReportRequest> requests = Queries.list(session,
                    "select rr from ReportRequest rr "
                            + "left join fetch rr.sourceRoom "
                            + "left join fetch rr.targetRoom "
                            + "where 1=1",
                    ReportRequest.class, where,
                    "rr.createdAt desc, rr.reportId desc", 0, max);
            if (requests.isEmpty()) {
                return List.of();
            }
            Map<Integer, Long> units = unitsByRequest(session, requests);

            List<StockMovement> movements = new ArrayList<>(requests.size());
            for (ReportRequest request : requests) {
                movements.add(new StockMovement(
                        request.getReportId(),
                        request.getActionType(),
                        Labels.route(request),
                        units.getOrDefault(request.getReportId(), 0L).intValue(),
                        request.getStatus(),
                        request.getCreatedAt()));
            }
            return movements;
        });
    }

    /** Αιτήματα που χρειάζονται προσοχή (τα 3 πιο πρόσφατα PENDING). */
    public List<ReportRequest> requestsNeedingAttention(int limit, Integer roomId) {
        return requestService.findPending(limit, roomId);
    }

    public List<RoomInventory> lowStockWatchlist(Integer roomId, int limit) {
        return inventoryService.findLowStock(roomId, limit);
    }

    // ------------------------------------------------------------------

    private List<RoomStock> distribution(Session session, Hql inventoryWhere) {
        List<Object[]> rows = Queries.rowsGrouped(session,
                "select r.roomId, r.roomCode, r.name, sum(ri.totalQuantity), sum(ri.minThreshold) "
                        + "from RoomInventory ri join ri.room r where 1=1",
                inventoryWhere,
                "r.roomId, r.roomCode, r.name",
                "r.roomCode");
        List<RoomStock> stocks = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            stocks.add(new RoomStock(
                    (Integer) row[0],
                    (String) row[1],
                    (String) row[2],
                    (int) Queries.asLong(row[3]),
                    (int) Queries.asLong(row[4])));
        }
        return stocks;
    }

    private Map<Integer, Long> unitsByRequest(Session session, List<ReportRequest> requests) {
        List<Integer> ids = requests.stream().map(ReportRequest::getReportId).toList();
        List<Object[]> sums = session.createQuery(
                        "select ri.reportRequest.reportId, sum(ri.quantity) "
                                + "from RequestItem ri "
                                + "where ri.reportRequest.reportId in :ids "
                                + "group by ri.reportRequest.reportId",
                        Object[].class)
                .setParameter("ids", ids)
                .getResultList();
        Map<Integer, Long> units = new HashMap<>();
        for (Object[] row : sums) {
            units.put((Integer) row[0], Queries.asLong(row[1]));
        }
        return units;
    }
}
