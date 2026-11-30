package com.example.compview.dto;

import com.example.compview.model.Component;

/**
 * Γραμμή του καταλόγου εξαρτημάτων: το entity μαζί με τα συγκεντρωτικά μεγέθη που
 * εμφανίζονται στις στήλες {@code colLabsWithStock} / {@code colTotalStock}.
 */
public record ComponentRow(Component component, long labsWithStock, long totalStock) {

    public Integer componentId() {
        return component.getComponentId();
    }

    public String code() {
        return component.getComponentCode();
    }

    public String name() {
        return component.getName();
    }

    public String category() {
        return component.getComponentType();
    }

    public String description() {
        return component.getDescription();
    }
}
