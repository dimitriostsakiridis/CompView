package com.example.compview.dto;

import com.example.compview.model.ActionType;
import com.example.compview.model.RequestStatus;

import java.time.LocalDateTime;

/** Γραμμή της λίστας «πρόσφατες κινήσεις» του Dashboard. */
public record StockMovement(Integer reportId, ActionType actionType, String route,
                            Integer units, RequestStatus status, LocalDateTime createdAt) {
}
