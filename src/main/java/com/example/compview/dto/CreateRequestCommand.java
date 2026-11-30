package com.example.compview.dto;

import com.example.compview.model.ActionType;

import java.util.List;

/**
 * Εντολή δημιουργίας αίτησης Master-Detail ({@code ReportRequest} + {@code RequestItem}).
 *
 * @param actionType  τύπος ενέργειας
 * @param requesterId ο χρήστης που υποβάλλει
 * @param recipientId ο παραλήπτης (προαιρετικός)
 * @param sourceRoomId αίθουσα προέλευσης (απαιτείται για INTER_ROOM_SUPPLY/DESTRUCTION/RESERVATION)
 * @param targetRoomId αίθουσα προορισμού (απαιτείται για INTER_ROOM_SUPPLY/RECEIPT/UNIVERSITY_SHORTAGE)
 * @param content      αιτιολόγηση
 * @param lines        γραμμές (εξάρτημα + ποσότητα)
 */
public record CreateRequestCommand(ActionType actionType, Integer requesterId, Integer recipientId,
                                   Integer sourceRoomId, Integer targetRoomId, String content,
                                   List<Line> lines) {

    /** Μία γραμμή της αίτησης. */
    public record Line(Integer componentId, Integer quantity) {
    }
}
