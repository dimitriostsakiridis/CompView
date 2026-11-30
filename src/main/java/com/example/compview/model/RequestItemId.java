package com.example.compview.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

/**
 * Composite primary key of {@code request_item}: (report_id, component_id).
 */
@Embeddable
public class RequestItemId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "report_id", nullable = false)
    private Integer reportId;

    @Column(name = "component_id", nullable = false)
    private Integer componentId;

    public RequestItemId() {
    }

    public RequestItemId(Integer reportId, Integer componentId) {
        this.reportId = reportId;
        this.componentId = componentId;
    }

    public Integer getReportId() {
        return reportId;
    }

    public void setReportId(Integer reportId) {
        this.reportId = reportId;
    }

    public Integer getComponentId() {
        return componentId;
    }

    public void setComponentId(Integer componentId) {
        this.componentId = componentId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RequestItemId that)) {
            return false;
        }
        return Objects.equals(reportId, that.reportId)
                && Objects.equals(componentId, that.componentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(reportId, componentId);
    }

    @Override
    public String toString() {
        return "RequestItemId{reportId=" + reportId + ", componentId=" + componentId + '}';
    }
}
