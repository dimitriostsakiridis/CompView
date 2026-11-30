package com.example.compview.dto;

/** Φίλτρο διαθεσιμότητας για τον κατάλογο εξαρτημάτων. */
public enum Availability {
    ALL("Όλα"),
    IN_STOCK("Με απόθεμα"),
    OUT_OF_STOCK("Χωρίς απόθεμα");

    private final String label;

    Availability(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
