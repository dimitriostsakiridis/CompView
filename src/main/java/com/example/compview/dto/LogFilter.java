package com.example.compview.dto;

import java.time.LocalDate;

/** Φίλτρο για τον read-only πίνακα {@code SystemLog}. */
public record LogFilter(LocalDate from, LocalDate to, Integer actorId, String actionType,
                        String text, int page, int pageSize) {

    public static final int PAGE_SIZE = 20;

    public static LogFilter all() {
        return new LogFilter(null, null, null, null, null, 0, PAGE_SIZE);
    }

    public LogFilter withPage(int newPage) {
        return new LogFilter(from, to, actorId, actionType, text,
                Math.max(0, newPage), pageSize);
    }
}
