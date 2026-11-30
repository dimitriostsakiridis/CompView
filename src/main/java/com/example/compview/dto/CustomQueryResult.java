package com.example.compview.dto;

import com.example.compview.model.ActionType;
import com.example.compview.model.RequestStatus;

import java.time.LocalDate;

/**
 * Ενοποιημένη γραμμή αποτελέσματος για τον πίνακα του DynSearchReports
 * ({@code TableView<CustomQueryResult>}).
 */
public record CustomQueryResult(String recordId, String componentCode, ActionType actionType,
                                String roomRoute, RequestStatus status, LocalDate date,
                                Integer quantity) {
}
