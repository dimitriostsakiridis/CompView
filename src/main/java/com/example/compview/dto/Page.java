package com.example.compview.dto;

import java.util.List;

/**
 * Μία σελίδα αποτελεσμάτων (pagination) για τα TableView των views.
 *
 * @param content       τα στοιχεία της τρέχουσας σελίδας
 * @param totalElements συνολικό πλήθος εγγραφών
 * @param pageIndex     δείκτης σελίδας, 0-based
 * @param pageSize      μέγεθος σελίδας
 */
public record Page<T>(List<T> content, long totalElements, int pageIndex, int pageSize) {

    public static <T> Page<T> empty(int pageSize) {
        return new Page<>(List.of(), 0L, 0, pageSize);
    }

    public int totalPages() {
        if (pageSize <= 0) {
            return 1;
        }
        return Math.max(1, (int) Math.ceil(totalElements / (double) pageSize));
    }

    public boolean hasPrevious() {
        return pageIndex > 0;
    }

    public boolean hasNext() {
        return pageIndex + 1 < totalPages();
    }

    public boolean isEmpty() {
        return content.isEmpty();
    }

    /** 1-based index του πρώτου στοιχείου («1–12 από 45»). */
    public int fromIndex() {
        return totalElements == 0 ? 0 : pageIndex * pageSize + 1;
    }

    /** 1-based index του τελευταίου στοιχείου. */
    public int toIndex() {
        return (int) Math.min((long) (pageIndex + 1) * pageSize, totalElements);
    }

    /** Περιγραφή εύρους για το footer, π.χ. {@code 1–12 από 45}. */
    public String rangeLabel() {
        if (totalElements == 0) {
            return "0 από 0";
        }
        return fromIndex() + "–" + toIndex() + " από " + totalElements;
    }
}
