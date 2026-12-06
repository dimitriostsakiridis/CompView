package com.example.compview.dto;

import com.example.compview.model.RequestStatus;

/**
 * Φίλτρο για τη λίστα αιτήσεων (All / Incoming / Sent / Shortage).
 * Το roomId περιορίζει σε αιτήσεις που αφορούν μία αίθουσα (πηγή ή προορισμό).
 * Το χρησιμοποιεί το All για τον καθηγητή.
 */
public record RequestFilter(Integer requesterId, Integer recipientId, boolean shortageOnly,
                            RequestStatus status, String text, Integer roomId,
                            int page, int pageSize) {

    public static final int PAGE_SIZE = 15;

    public static RequestFilter all() {
        return new RequestFilter(null, null, false, null, null, null, 0, PAGE_SIZE);
    }

    public RequestFilter withPage(int newPage) {
        return new RequestFilter(requesterId, recipientId, shortageOnly, status, text, roomId,
                Math.max(0, newPage), pageSize);
    }
}
