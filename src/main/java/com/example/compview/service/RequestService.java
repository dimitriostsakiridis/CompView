package com.example.compview.service;

import com.example.compview.dto.CreateRequestCommand;
import com.example.compview.dto.Page;
import com.example.compview.dto.RequestFilter;
import com.example.compview.dto.RequestTabCounts;
import com.example.compview.model.ActionType;
import com.example.compview.model.AppUser;
import com.example.compview.model.Component;
import com.example.compview.model.ReportRequest;
import com.example.compview.model.RequestItem;
import com.example.compview.model.RequestStatus;
import com.example.compview.model.Room;
import com.example.compview.model.UserRole;
import com.example.compview.util.AppException;
import com.example.compview.util.HibernateUtil;
import com.example.compview.util.Hql;
import com.example.compview.util.Labels;
import com.example.compview.util.Queries;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Λογική για τις αιτήσεις (report_request) και τις γραμμές τους.
 * Η δημιουργία γράφει αίτηση + γραμμές μαζί, η απόρριψη αλλάζει μόνο το status
 * (το audit το γράφει ο trigger) και η έγκριση περνάει από τη διαδικασία
 * process_request_approval.
 */
public class RequestService {

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    public Page<ReportRequest> search(RequestFilter filter) {
        String like = ComponentService.normalizeLike(filter.text());
        int page = Math.max(0, filter.page());

        return HibernateUtil.read(session -> {
            Hql where = new Hql("");
            where.andIf(filter.requesterId(), "rr.requester.userId = :requesterId", "requesterId");
            where.andIf(filter.recipientId(), "rr.recipient.userId = :recipientId", "recipientId");
            where.andIf(filter.status(), "rr.status = :status", "status");
            if (filter.shortageOnly()) {
                where.and("rr.actionType = :actionType", "actionType", ActionType.UNIVERSITY_SHORTAGE);
            }
            if (filter.roomId() != null) {
                // Μια αίτηση αφορά την αίθουσα αν είναι πηγή ή προορισμός. Το γράφω
                // με υπο-ερώτημα για να μη χρειαστεί join στο κύριο query.
                where.and("rr.reportId in ("
                                + "select rr2.reportId from ReportRequest rr2 "
                                + "left join rr2.sourceRoom srcRoom "
                                + "left join rr2.targetRoom tgtRoom "
                                + "where srcRoom.roomId = :roomId or tgtRoom.roomId = :roomId)",
                        "roomId", filter.roomId());
            }
            where.andIf(like, "(lower(rr.content) like :like or lower(rr.requester.username) like :like)", "like");

            long total = Queries.count(session,
                    "select count(rr) from ReportRequest rr where 1=1", where);
            List<ReportRequest> rows = Queries.list(session,
                    "select rr from ReportRequest rr "
                            + "left join fetch rr.requester "
                            + "left join fetch rr.recipient "
                            + "left join fetch rr.sourceRoom "
                            + "left join fetch rr.targetRoom "
                            + "where 1=1",
                    ReportRequest.class, where,
                    "rr.createdAt desc, rr.reportId desc",
                    page * filter.pageSize(), filter.pageSize());
            return new Page<>(rows, total, page, filter.pageSize());
        });
    }

    /** Η αίτηση με όλες τις συσχετίσεις της φορτωμένες (για το detail pane). */
    public ReportRequest findDetail(Integer reportId) {
        if (reportId == null) {
            return null;
        }
        return HibernateUtil.read(session -> session.createQuery(
                        "select rr from ReportRequest rr "
                                + "left join fetch rr.requester "
                                + "left join fetch rr.recipient "
                                + "left join fetch rr.sourceRoom "
                                + "left join fetch rr.targetRoom "
                                + "where rr.reportId = :reportId",
                        ReportRequest.class)
                .setParameter("reportId", reportId)
                .setMaxResults(1)
                .getResultList()
                .stream()
                .findFirst()
                .orElse(null));
    }

    public List<RequestItem> findItems(Integer reportId) {
        if (reportId == null) {
            return List.of();
        }
        return HibernateUtil.read(session -> session.createQuery(
                        "select ri from RequestItem ri join fetch ri.component c "
                                + "where ri.reportRequest.reportId = :reportId order by c.componentCode",
                        RequestItem.class)
                .setParameter("reportId", reportId)
                .getResultList());
    }

    public long countByStatus(RequestStatus status) {
        Hql where = new Hql("");
        where.and("rr.status = :status", "status", status);
        return HibernateUtil.read(session -> Queries.count(session,
                "select count(rr) from ReportRequest rr where 1=1", where));
    }

    public long countPending() {
        return countByStatus(RequestStatus.PENDING);
    }

    /**
     * Τα νούμερα των tabs, με ένα query.
     * All = όλα (ή μόνο της αίθουσας, αν δοθεί roomId), Incoming = εκκρεμή προς τον
     * χρήστη, Sent = όσα έστειλε, Shortage = εκκρεμή UNIVERSITY_SHORTAGE.
     */
    public RequestTabCounts countTabs(Integer userId, Integer roomId) {
        return HibernateUtil.read(session -> {
            boolean roomScoped = roomId != null;
            String allExpression = roomScoped
                    ? "coalesce(sum(case when src.roomId = :roomId or tgt.roomId = :roomId "
                      + "then 1 else 0 end), 0)"
                    : "count(rr)";
            String shortageExpression = roomScoped
                    ? "coalesce(sum(case when rr.actionType = :shortage and rr.status = :pending "
                      + "and (src.roomId = :roomId or tgt.roomId = :roomId) then 1 else 0 end), 0)"
                    : "coalesce(sum(case when rr.actionType = :shortage "
                      + "and rr.status = :pending then 1 else 0 end), 0)";
            String joins = " left join rr.recipient rec left join rr.requester req";
            if (roomScoped) {
                joins += " left join rr.sourceRoom src left join rr.targetRoom tgt";
            }

            var query = session.createQuery(
                            "select " + allExpression + ", "
                                    + "coalesce(sum(case when rec.userId = :userId "
                                    + "and rr.status = :pending then 1 else 0 end), 0), "
                                    + "coalesce(sum(case when req.userId = :userId "
                                    + "then 1 else 0 end), 0), "
                                    + shortageExpression + " "
                                    + "from ReportRequest rr" + joins,
                            Object[].class)
                    .setParameter("userId", userId)
                    .setParameter("pending", RequestStatus.PENDING)
                    .setParameter("shortage", ActionType.UNIVERSITY_SHORTAGE);
            if (roomScoped) {
                query.setParameter("roomId", roomId);
            }

            List<Object[]> rows = query.getResultList();
            if (rows.isEmpty()) {
                return new RequestTabCounts(0L, 0L, 0L, 0L);
            }
            Object[] row = rows.get(0);
            return new RequestTabCounts(
                    Queries.asLong(row[0]),
                    Queries.asLong(row[1]),
                    Queries.asLong(row[2]),
                    Queries.asLong(row[3]));
        });
    }

    public List<ReportRequest> findPending(int limit) {
        return findPending(limit, null);
    }

    public List<ReportRequest> findPending(int limit, Integer roomId) {
        Hql where = new Hql("");
        where.and("rr.status = :status", "status", RequestStatus.PENDING);
        if (roomId != null) {
            where.and("rr.reportId in ("
                    + "select rr2.reportId from ReportRequest rr2 "
                    + "left join rr2.sourceRoom src "
                    + "left join rr2.targetRoom tgt "
                    + "where src.roomId = :roomId or tgt.roomId = :roomId)",
                    "roomId", roomId);
        }
        return HibernateUtil.read(session -> Queries.list(session,
                "select rr from ReportRequest rr "
                        + "left join fetch rr.requester "
                        + "left join fetch rr.recipient "
                        + "left join fetch rr.sourceRoom "
                        + "left join fetch rr.targetRoom "
                        + "where 1=1",
                ReportRequest.class, where,
                "rr.createdAt desc", 0, Math.max(1, limit)));
    }

    // ------------------------------------------------------------------
    // Create (master-detail)
    // ------------------------------------------------------------------

    /**
     * Δημιουργεί {@code ReportRequest} + {@code RequestItem} σε μία συναλλαγή.
     *
     * @return το {@code report_id} της νέας αίτησης
     */
    public Integer create(CreateRequestCommand command) {
        validate(command);
        if (command.actionType() == ActionType.UNIVERSITY_SHORTAGE
                && !SessionContext.isAdmin() && !SessionContext.isLabManager()) {
            throw new AppException("Τα αιτήματα παροχής υλικού δημιουργούνται μόνο "
                    + "από υπεύθυνο εργαστηρίου ή διαχειριστή.");
        }
        Integer requesterId = command.requesterId() != null
                ? command.requesterId()
                : SessionContext.getUserId();
        if (requesterId == null) {
            throw new AppException("Δεν υπάρχει ενεργός χρήστης για την υποβολή της αίτησης.");
        }

        Map<Integer, Integer> lines = mergeLines(command.lines());

        return HibernateUtil.write(session -> {
            AppUser requester = session.find(AppUser.class, requesterId);
            if (requester == null) {
                throw new AppException("Ο χρήστης που υποβάλλει την αίτηση δεν βρέθηκε.");
            }
            AppUser recipient = command.recipientId() == null
                    ? null
                    : session.find(AppUser.class, command.recipientId());
            Room source = command.sourceRoomId() == null
                    ? null
                    : session.find(Room.class, command.sourceRoomId());
            Room target = command.targetRoomId() == null
                    ? null
                    : session.find(Room.class, command.targetRoomId());

            ReportRequest request = new ReportRequest();
            request.setRequester(requester);
            request.setRecipient(recipient);
            request.setSourceRoom(source);
            request.setTargetRoom(target);
            request.setActionType(command.actionType());
            request.setContent(command.content() == null ? null : command.content().strip());
            request.setStatus(RequestStatus.PENDING);
            request.setCreatedAt(LocalDateTime.now());

            for (Map.Entry<Integer, Integer> line : lines.entrySet()) {
                Component component = session.find(Component.class, line.getKey());
                if (component == null) {
                    throw new AppException("Ένα από τα εξαρτήματα της αίτησης δεν βρέθηκε.");
                }
                // addItem συγχρονίζει τη συσχέτιση και το RequestItemId.
                request.addItem(new RequestItem(null, component, line.getValue()));
            }

            session.persist(request);
            session.flush();
            // Το report_id υπάρχει τώρα, οπότε περνάει και στα ids των γραμμών.
            request.syncItemIds();
            return request.getReportId();
        });
    }

    // ------------------------------------------------------------------
    // Approve / Reject
    // ------------------------------------------------------------------

    /**
     * Εγκρίνει την αίτηση καλώντας τη process_request_approval.
     * Η διαδικασία κλειδώνει την αίτηση, ελέγχει το απόθεμα και κάνει την κίνηση.
     * Αν κάτι λείπει, γίνεται rollback σε όλη τη συναλλαγή.
     * ADMIN βλέπει όλα. PROFESSOR/LAB_MANAGER μόνο όσα έχουν αυτούς recipient.
     * Τα UNIVERSITY_SHORTAGE (παροχή υλικού) εγκρίνονται μόνο από ADMIN.
     */
    public void approve(Integer reportId) {
        if (reportId == null) {
            throw new AppException("Επιλέξτε αίτημα προς έγκριση.");
        }
        SessionContext.requireAnyRole("εγκρίνετε αιτήματα",
                UserRole.ADMIN, UserRole.LAB_MANAGER, UserRole.PROFESSOR);
        Integer approverId = SessionContext.getUserId();
        HibernateUtil.withRepeatableRead(session -> {
            ReportRequest request = session.find(ReportRequest.class, reportId);
            if (request == null) {
                throw new AppException("Το αίτημα δεν βρέθηκε.");
            }
            requireReviewScope(request);
            StoredProcedures.approveRequest(session, reportId, approverId);
            return null;
        });
    }

    /**
     * Απορρίπτει εκκρεμή αίτηση. Η σημείωση πάει στο content (δεν υπάρχει
     * ξεχωριστή στήλη) και το audit το γράφει ο trigger.
     * Ίδιοι κανόνες ρόλων με την approve().
     */
    public Integer reject(Integer reportId, String note) {
        if (reportId == null) {
            throw new AppException("Επιλέξτε αίτημα προς απόρριψη.");
        }
        SessionContext.requireAnyRole("απορρίψετε αιτήματα",
                UserRole.ADMIN, UserRole.LAB_MANAGER, UserRole.PROFESSOR);
        return HibernateUtil.write(session -> {
            ReportRequest request = session.find(ReportRequest.class, reportId);
            if (request == null) {
                throw new AppException("Το αίτημα δεν βρέθηκε.");
            }
            requireReviewScope(request);
            if (request.getStatus() != RequestStatus.PENDING) {
                throw new AppException("Μόνο εκκρεμή αιτήματα μπορούν να απορριφθούν "
                        + "(τρέχουσα κατάσταση: " + Labels.status(request.getStatus()) + ").");
            }
            request.setStatus(RequestStatus.REJECTED);
            if (note != null && !note.isBlank()) {
                String existing = request.getContent() == null ? "" : request.getContent().strip();
                request.setContent((existing.isEmpty() ? "" : existing + "\n")
                        + "[Απόρριψη] " + note.strip());
            }
            session.flush();
            return request.getReportId();
        });
    }

    /**
     * ADMIN μπορεί να εγκρίνει/απορρίψει τα πάντα. PROFESSOR και LAB_MANAGER
     * μόνο όσα έχουν αυτούς recipient. Τα αιτήματα παροχής υλικού
     * (UNIVERSITY_SHORTAGE) τα χειρίζεται μόνο ADMIN.
     */
    private static void requireReviewScope(ReportRequest request) {
        if (SessionContext.isAdmin()) {
            return;
        }
        if (request.getActionType() == ActionType.UNIVERSITY_SHORTAGE) {
            throw new AppException("Τα αιτήματα παροχής υλικού εγκρίνονται μόνο από διαχειριστή.");
        }
        Integer userId = SessionContext.getUserId();
        Integer recipientId = request.getRecipient() == null
                ? null : request.getRecipient().getUserId();
        if (userId == null || !userId.equals(recipientId)) {
            throw new AppException("Μπορείτε να εγκρίνετε ή να απορρίψετε μόνο αιτήματα "
                    + "που απευθύνονται σε εσάς.");
        }
    }

    /** Καλεί τη check_and_create_shortage για μία αίθουσα/εξάρτημα. */
    public void checkAndCreateShortage(int roomId, int componentId) {
        SessionContext.requireAnyRole("ζητήσετε παροχή υλικού",
                UserRole.ADMIN, UserRole.LAB_MANAGER);
        HibernateUtil.write(session -> {
            StoredProcedures.checkAndCreateShortage(session, roomId, componentId);
            return null;
        });
    }

    /**
     * Γράφει πόσο απόθεμα έχει η αίθουσα προέλευσης για κάθε γραμμή.
     * Όλα διαβάζονται σε ένα read block (αίθουσα, γραμμές, διαθεσιμότητα), χωρίς
     * πολλαπλά sessions.
     */
    public String describeSourceStock(ReportRequest request) {
        if (request == null || request.getReportId() == null) {
            return Labels.EMPTY;
        }
        Integer reportId = request.getReportId();

        return HibernateUtil.read(session -> {
            Integer sourceRoomId = session.createQuery(
                            "select rr.sourceRoom.roomId from ReportRequest rr "
                                    + "where rr.reportId = :reportId",
                            Integer.class)
                    .setParameter("reportId", reportId)
                    .setMaxResults(1)
                    .getResultList()
                    .stream()
                    .findFirst()
                    .orElse(null);
            if (sourceRoomId == null) {
                return Labels.EMPTY;
            }

            // Ένα query για όλες τις γραμμές της αίτησης (με το εξάρτημά τους).
            List<RequestItem> items = session.createQuery(
                            "select ri from RequestItem ri join fetch ri.component c "
                                    + "where ri.reportRequest.reportId = :reportId "
                                    + "order by c.componentCode",
                            RequestItem.class)
                    .setParameter("reportId", reportId)
                    .getResultList();
            if (items.isEmpty()) {
                return Labels.EMPTY;
            }

            List<Integer> componentIds = new ArrayList<>();
            for (RequestItem item : items) {
                if (item.getComponent() != null && item.getComponent().getComponentId() != null) {
                    componentIds.add(item.getComponent().getComponentId());
                }
            }
            // Ένα query για τη διαθεσιμότητα όλων των εξαρτημάτων (όχι N+1), στο ίδιο session.
            Map<Integer, Integer> available =
                    InventoryService.readAvailability(session, sourceRoomId, componentIds);

            StringBuilder text = new StringBuilder();
            for (RequestItem item : items) {
                if (text.length() > 0) {
                    text.append(" · ");
                }
                Integer componentId = item.getComponent() == null ? null : item.getComponent().getComponentId();
                text.append(item.getComponent() == null ? Labels.EMPTY : item.getComponent().getComponentCode())
                        .append(": ").append(available.getOrDefault(componentId, 0));
            }
            return text.toString();
        });
    }

    // ------------------------------------------------------------------
    // Validation
    // ------------------------------------------------------------------

    private void validate(CreateRequestCommand command) {
        if (command == null || command.actionType() == null) {
            throw new AppException("Επιλέξτε τύπο ενέργειας.");
        }
        if (command.lines() == null || command.lines().isEmpty()) {
            throw new AppException("Προσθέστε τουλάχιστον μία γραμμή στην αίτηση.");
        }
        for (CreateRequestCommand.Line line : command.lines()) {
            if (line == null || line.componentId() == null) {
                throw new AppException("Κάθε γραμμή πρέπει να έχει εξάρτημα.");
            }
            if (line.quantity() == null || line.quantity() <= 0) {
                throw new AppException("Κάθε γραμμή πρέπει να έχει θετική ποσότητα.");
            }
        }

        ActionType action = command.actionType();
        boolean needsSource = action == ActionType.INTER_ROOM_SUPPLY
                || action == ActionType.DESTRUCTION
                || action == ActionType.RESERVATION;
        boolean needsTarget = action == ActionType.INTER_ROOM_SUPPLY
                || action == ActionType.RECEIPT
                || action == ActionType.UNIVERSITY_SHORTAGE;

        if (needsSource && command.sourceRoomId() == null) {
            throw new AppException("Ο τύπος «" + Labels.action(action) + "» απαιτεί αίθουσα προέλευσης.");
        }
        if (needsTarget && command.targetRoomId() == null) {
            throw new AppException("Ο τύπος «" + Labels.action(action) + "» απαιτεί αίθουσα προορισμού.");
        }
        if (action == ActionType.INTER_ROOM_SUPPLY
                && Objects.equals(command.sourceRoomId(), command.targetRoomId())) {
            throw new AppException("Η αίθουσα προέλευσης και η αίθουσα προορισμού πρέπει να διαφέρουν.");
        }
    }

    private Map<Integer, Integer> mergeLines(List<CreateRequestCommand.Line> lines) {
        Map<Integer, Integer> merged = new LinkedHashMap<>();
        for (CreateRequestCommand.Line line : lines) {
            merged.merge(line.componentId(), line.quantity(), Integer::sum);
        }
        return merged;
    }
}
