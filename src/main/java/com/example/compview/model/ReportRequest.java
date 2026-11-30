package com.example.compview.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * Table {@code report_request(report_id, requester_id, recipient_id,
 * source_room_id, target_room_id, action_type, content, status, created_at)}.
 */
@Entity
@Table(name = "report_request")
public class ReportRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "report_id")
    private Integer reportId;

    @ManyToOne
    @JoinColumn(name = "requester_id", nullable = false)
    private AppUser requester;

    @ManyToOne
    @JoinColumn(name = "recipient_id")
    private AppUser recipient;

    @ManyToOne
    @JoinColumn(name = "source_room_id")
    private Room sourceRoom;

    @ManyToOne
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

    @OneToMany(mappedBy = "reportRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RequestItem> items = new ArrayList<>();

    public ReportRequest() {
    }

    /** Adds a line item and keeps both sides of the association in sync. */
    public void addItem(RequestItem item) {
        items.add(item);
        item.setReportRequest(this);
        if (item.getId() == null) {
            item.setId(new RequestItemId(reportId, item.getComponent() != null
                    ? item.getComponent().getComponentId() : null));
        }
    }

    public void removeItem(RequestItem item) {
        items.remove(item);
        item.setReportRequest(null);
    }

    public Integer getReportId() {
        return reportId;
    }

    public void setReportId(Integer reportId) {
        this.reportId = reportId;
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
