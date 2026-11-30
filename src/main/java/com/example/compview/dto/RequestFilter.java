package com.example.compview.dto;

import com.example.compview.model.RequestStatus;

/**
 * Φίλτρο για τη λίστα αιτήσεων (tabs: όλα / εισερχόμενα / απεσταλμένα / ελλείψεις).
 */
public record RequestFilter(Integer requesterId, Integer recipientId, boolean shortageOnly,
                            RequestStatus status, String text, int page, int pageSize) {

    public static final int PAGE_SIZE = 15;

    public static RequestFilter all() {
        return new RequestFilter(null, null, false, null, null, 0, PAGE_SIZE);
    }

    public RequestFilter withPage(int newPage) {
        return new RequestFilter(requesterId, recipientId, shortageOnly, status, text,
                Math.max(0, newPage), pageSize);
    }
}
