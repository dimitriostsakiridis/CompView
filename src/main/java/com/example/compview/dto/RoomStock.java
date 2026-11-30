package com.example.compview.dto;

/** Απόθεμα ενός εξαρτήματος σε μία αίθουσα (πίνακας «Stock by room» του καταλόγου). */
public record RoomStock(Integer roomId, String roomCode, String roomName,
                        Integer quantity, Integer threshold) {

    public boolean belowThreshold() {
        return quantity != null && threshold != null && quantity < threshold;
    }
}
