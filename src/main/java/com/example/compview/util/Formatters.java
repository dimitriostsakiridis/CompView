package com.example.compview.util;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Μορφοποίηση ημερομηνιών/αριθμών για τα JavaFX views (ελληνικό locale, dd/MM/yyyy).
 */
public final class Formatters {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.ROOT);
    private static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.ROOT);

    private Formatters() {
    }

    public static String date(LocalDate value) {
        return value == null ? "—" : DATE.format(value);
    }

    public static String dateTime(LocalDateTime value) {
        return value == null ? "—" : DATE_TIME.format(value);
    }

    public static String number(long value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', '.');
    }

    public static String units(Integer value) {
        return value == null ? "—" : number(value);
    }

    public static String fileStamp() {
        return FILE_STAMP.format(LocalDateTime.now());
    }

    /** Σχετικός χρόνος για τη λίστα «χρειάζονται προσοχή» του Dashboard. */
    public static String relative(LocalDateTime value) {
        if (value == null) {
            return "—";
        }
        Duration elapsed = Duration.between(value, LocalDateTime.now());
        if (elapsed.isNegative()) {
            return "μόλις τώρα";
        }
        long minutes = elapsed.toMinutes();
        if (minutes < 1) {
            return "μόλις τώρα";
        }
        if (minutes < 60) {
            return "πριν " + minutes + (minutes == 1 ? " λεπτό" : " λεπτά");
        }
        long hours = elapsed.toHours();
        if (hours < 24) {
            return "πριν " + hours + (hours == 1 ? " ώρα" : " ώρες");
        }
        long days = elapsed.toDays();
        if (days < 30) {
            return "πριν " + days + (days == 1 ? " ημέρα" : " ημέρες");
        }
        return date(value.toLocalDate());
    }

    /** Κόβει μεγάλα κείμενα για στήλες πίνακα. */
    public static String shortText(String value, int maxLength) {
        if (value == null) {
            return "—";
        }
        String trimmed = value.strip();
        if (trimmed.length() <= maxLength) {
            return trimmed.isEmpty() ? "—" : trimmed;
        }
        return trimmed.substring(0, Math.max(0, maxLength - 1)) + "…";
    }
}
