package com.example.compview.model;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

import java.io.Serializable;

/**
 * Table {@code request_item(report_id, component_id, quantity)}.
 * Composite primary key: (report_id, component_id).
 */
@Entity
@Table(name = "request_item")
public class RequestItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @EmbeddedId
    private RequestItemId id;

    @ManyToOne
    @MapsId("reportId")
    @JoinColumn(name = "report_id", nullable = false)
    private ReportRequest reportRequest;

    @ManyToOne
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
        this.id = new RequestItemId(
                reportRequest != null ? reportRequest.getReportId() : null,
                component != null ? component.getComponentId() : null);
    }

    public RequestItemId getId() {
        return id;
    }

    public void setId(RequestItemId id) {
        this.id = id;
    }

    public ReportRequest getReportRequest() {
        return reportRequest;
    }

    public void setReportRequest(ReportRequest reportRequest) {
        this.reportRequest = reportRequest;
    }

    public Component getComponent() {
        return component;
    }

    public void setComponent(Component component) {
        this.component = component;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    @Override
    public String toString() {
        return "RequestItem{reportId=" + (id != null ? id.getReportId() : null)
                + ", component=" + (component != null ? component.getComponentCode() : null)
                + ", quantity=" + quantity + '}';
    }
}
