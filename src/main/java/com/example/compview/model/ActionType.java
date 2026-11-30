package com.example.compview.model;

/**
 * Actions stored in {@code report_request.action_type}.
 */
public enum ActionType {
    /** Transfer between two rooms: source room decreases, target room increases. */
    INTER_ROOM_SUPPLY,
    /** Incoming supply covering a university shortage: target room increases. */
    UNIVERSITY_SHORTAGE,
    /** Reception of new stock: destination room increases. */
    RECEIPT,
    /** Destruction of damaged/expired units: source room decreases. */
    DESTRUCTION,
    /** Soft hold: availability is checked but quantities are left unchanged. */
    RESERVATION
}
