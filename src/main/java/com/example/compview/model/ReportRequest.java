package com.example.compview.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Πίνακας report_request (μία αίτηση/κίνηση).
 *
 * <p>Οι σχέσεις requester/recipient/sourceRoom/targetRoom είναι LAZY. Τις
 * φορτώνουμε με join fetch όπου τις χρειαζόμαστε (λίστα, detail), για να μη
 * γίνονται άσκοπα joins στα υπόλοιπα queries.</p>
 */
@Entity
@Table(name = "report_request")
public class ReportRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "report_id")
    private Integer reportId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requester_id", nullable = false)
    private AppUser requester;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id")
    private AppUser recipient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_room_id")
    private Room sourceRoom;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_room_id")
    private Room targetRoom;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 30)
    private ActionType actionType;

    @Column(name = "content", columnDefinition = "text")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RequestStatus status = RequestStatus.PENDING;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToMany(mappedBy = "reportRequest", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.LAZY)
    private List<RequestItem> items = new ArrayList<>();

    public ReportRequest() {
    }

    /**
     * Προσθέτει μία γραμμή και ενημερώνει το id της.
     * Το report_id είναι null πριν το persist, οπότε το RequestItemId ξεκινά με
     * reportId == null και το συμπληρώνει το Hibernate. Μετά το flush καλούμε
     * syncItemIds() για να πάρει το κανονικό id.
     */
    public void addItem(RequestItem item) {
        if (item == null) {
            return;
        }
        items.add(item);
        // Το setter συγχρονίζει και το RequestItemId.
        item.setReportRequest(this);
        item.syncId();
    }

    public void removeItem(RequestItem item) {
        items.remove(item);
        // Δεν μηδενίζουμε το id. Το orphan removal το χρειάζεται για να βρει τη γραμμή.
        item.detachReportRequest();
    }

    /** Ξαναπερνάει το report_id σε όλα τα RequestItemId (καλείται μετά το flush). */
    public void syncItemIds() {
        for (RequestItem item : items) {
            if (item != null) {
                item.syncId();
            }
        }
    }

    public Integer getReportId() {
        return reportId;
    }

    public void setReportId(Integer reportId) {
        this.reportId = reportId;
        syncItemIds();
    }

    public AppUser getRequester() {
        return requester;
    }

    public void setRequester(AppUser requester) {
        this.requester = requester;
    }

    public AppUser getRecipient() {
        return recipient;
    }

    public void setRecipient(AppUser recipient) {
        this.recipient = recipient;
    }

    public Room getSourceRoom() {
        return sourceRoom;
    }

    public void setSourceRoom(Room sourceRoom) {
        this.sourceRoom = sourceRoom;
    }

    public Room getTargetRoom() {
        return targetRoom;
    }

    public void setTargetRoom(Room targetRoom) {
        this.targetRoom = targetRoom;
    }

    public ActionType getActionType() {
        return actionType;
    }

    public void setActionType(ActionType actionType) {
        this.actionType = actionType;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public void setStatus(RequestStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<RequestItem> getItems() {
        return items;
    }

    public void setItems(List<RequestItem> items) {
        this.items = items;
    }

    @Override
    public String toString() {
        return "ReportRequest{reportId=" + reportId + ", actionType=" + actionType
                + ", status=" + status + '}';
    }
}
