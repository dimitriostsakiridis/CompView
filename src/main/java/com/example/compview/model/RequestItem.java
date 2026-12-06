package com.example.compview.model;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

import java.io.Serializable;

/**
 * Πίνακας request_item: μία γραμμή αίτησης (report_id, component_id, quantity).
 * Το id είναι σύνθετο και το φτιάχνει το Hibernate από τα @MapsId.
 */
@Entity
@Table(name = "request_item")
public class RequestItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @EmbeddedId
    private RequestItemId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("reportId")
    @JoinColumn(name = "report_id", nullable = false)
    private ReportRequest reportRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("componentId")
    @JoinColumn(name = "component_id", nullable = false)
    private Component component;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    public RequestItem() {
    }

    public RequestItem(ReportRequest reportRequest, Component component, Integer quantity) {
        this.reportRequest = reportRequest;
        this.component = component;
        this.quantity = quantity;
        syncId();
    }

    public RequestItemId getId() {
        return id;
    }

    /** Χρησιμοποιείται από το Hibernate. Κανονικά το id το φτιάχνει το syncId(). */
    public void setId(RequestItemId id) {
        this.id = id;
    }

    public ReportRequest getReportRequest() {
        return reportRequest;
    }

    public void setReportRequest(ReportRequest reportRequest) {
        this.reportRequest = reportRequest;
        syncId();
    }

    public Component getComponent() {
        return component;
    }

    public void setComponent(Component component) {
        this.component = component;
        syncId();
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    /**
     * Κρατάει το RequestItemId ίδιο με τα reportRequest/component.
     * Το id πρέπει να υπάρχει ως αντικείμενο (έστω με null reportId), γιατί το
     * Hibernate το γεμίζει μέσω setters. Αν είναι null, σκάει με NPE στο persist.
     */
    void syncId() {
        Integer reportId = reportRequest == null ? null : reportRequest.getReportId();
        Integer componentId = component == null ? null : component.getComponentId();
        if (id == null) {
            id = new RequestItemId(reportId, componentId);
        } else {
            id.setReportId(reportId);
            id.setComponentId(componentId);
        }
    }

    /** Αποσυνδέει τη γραμμή χωρίς να πειράξει το id (orphan removal). */
    void detachReportRequest() {
        this.reportRequest = null;
    }

    @Override
    public String toString() {
        // Διαβάζουμε μόνο ids, όχι lazy πεδία, ώστε να δουλεύει και εκτός session.
        Integer componentId = id != null
                ? id.getComponentId()
                : (component == null ? null : component.getComponentId());
        return "RequestItem{reportId=" + (id != null ? id.getReportId() : null)
                + ", componentId=" + componentId
                + ", quantity=" + quantity + '}';
    }
}
