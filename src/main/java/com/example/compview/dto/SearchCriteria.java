package com.example.compview.dto;

import com.example.compview.model.ActionType;
import com.example.compview.model.RequestStatus;

import java.time.LocalDate;

/**
 * Κριτήρια των δυναμικών αναζητήσεων (DynSearchReports): χρονικό εύρος, αίθουσα,
 * κατηγορία εξαρτήματος, τύπος ενέργειας και κατάσταση αίτησης.
 */
public record SearchCriteria(LocalDate from, LocalDate to, Integer roomId, String category,
                             ActionType action, RequestStatus status, String text,
                             int page, int pageSize) {

    public static final int PAGE_SIZE = 15;

    public static SearchCriteria empty() {
        return new SearchCriteria(null, null, null, null, null, null, null, 0, PAGE_SIZE);
    }

    public SearchCriteria withPage(int newPage) {
        return new SearchCriteria(from, to, roomId, category, action, status, text,
                Math.max(0, newPage), pageSize);
    }
}
