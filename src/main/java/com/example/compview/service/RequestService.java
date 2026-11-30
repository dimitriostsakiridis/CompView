package com.example.compview.service;

import com.example.compview.dto.CreateRequestCommand;
import com.example.compview.dto.Page;
import com.example.compview.dto.RequestFilter;
import com.example.compview.model.ActionType;
import com.example.compview.model.AppUser;
import com.example.compview.model.Component;
import com.example.compview.model.ReportRequest;
import com.example.compview.model.RequestItem;
import com.example.compview.model.RequestStatus;
import com.example.compview.model.Room;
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
 * Αιτήσεις ({@code report_request}) και γραμμές τους ({@code request_item}).
 *
 * <p>Η δημιουργία είναι Master-Detail (μία αίτηση + N γραμμές σε μία συναλλαγή), η
 * απόρριψη αλλάζει status (το audit το γράφει ο trigger) και η έγκριση εκτελείται
 * <b>αποκλειστικά</b> μέσω της αποθηκευμένης διαδικασίας
 * {@code process_request_approval}.</p>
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

    public List<ReportRequest> findPending(int limit) {
        Hql where = new Hql("");
        where.and("rr.status = :status", "status", RequestStatus.PENDING);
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
                RequestItem item = new RequestItem();
                item.setComponent(component);
                item.setQuantity(line.getValue());
                item.setReportRequest(request);
                request.getItems().add(item);
            }

            session.persist(request);
            session.flush();
            return request.getReportId();
        });
    }

    // ------------------------------------------------------------------
    // Approve / Reject
    // ------------------------------------------------------------------

    /**
     * Έγκριση μέσω {@code CALL process_request_approval(:reportId, :approverId)}.
     *
     * <p>Η διαδικασία κλειδώνει την αίτηση ({@code FOR UPDATE}), ελέγχει το απόθεμα
     * κάθε γραμμής και εκτελεί την κίνηση. Οποιαδήποτε έλλειψη προκαλεί exception
     * και rollback (τόσο της διαδικασίας όσο και της συναλλαγής του Hibernate).</p>
     */
    public void approve(Integer reportId) {
        if (reportId == null) {
            throw new AppException("Επιλέξτε αίτημα προς έγκριση.");
        }
        Integer approverId = SessionContext.getUserId();
        if (approverId == null) {
            throw new AppException("Δεν υπάρχει ενεργός χρήστης για την έγκριση.");
        }
        HibernateUtil.withRepeatableRead(session -> {
            StoredProcedures.approveRequest(session, reportId, approverId);
            return null;
        });
    }

    /**
     * Απόρριψη εκκρεμούς αίτησης. Η σημείωση προστίθεται στο {@code content} (το
     * schema δεν έχει ξεχωριστή στήλη σχολίου) και ο trigger γράφει το audit row.
     */
    public Integer reject(Integer reportId, String note) {
        if (reportId == null) {
            throw new AppException("Επιλέξτε αίτημα προς απόρριψη.");
        }
        return HibernateUtil.write(session -> {
            ReportRequest request = session.find(ReportRequest.class, reportId);
            if (request == null) {
                throw new AppException("Το αίτημα δεν βρέθηκε.");
            }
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

    /** «Request Supply» για συγκεκριμένη αίθουσα/εξάρτημα (βλ. {@link InventoryService#requestSupply}). */
    public void checkAndCreateShortage(int roomId, int componentId) {
        HibernateUtil.write(session -> {
            StoredProcedures.checkAndCreateShortage(session, roomId, componentId);
            return null;
        });
    }

    /** Πόσο απόθεμα έχει η αίθουσα προέλευσης για κάθε γραμμή (για το detail pane). */
    public String describeSourceStock(ReportRequest request) {
        if (request == null || request.getSourceRoom() == null || request.getSourceRoom().getRoomId() == null) {
            return Labels.EMPTY;
        }
        List<RequestItem> items = findItems(request.getReportId());
        if (items.isEmpty()) {
            return Labels.EMPTY;
        }
        List<Integer> componentIds = new ArrayList<>();
        for (RequestItem item : items) {
            if (item.getComponent() != null && item.getComponent().getComponentId() != null) {
                componentIds.add(item.getComponent().getComponentId());
            }
        }
        // Ένα query για όλα τα εξαρτήματα της αίτησης (όχι N+1).
        Map<Integer, Integer> available = new InventoryService()
                .availableFor(request.getSourceRoom().getRoomId(), componentIds);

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
