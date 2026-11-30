package com.example.compview.dto;

/**
 * Δυναμικό φίλτρο για τα αποθέματα αιθουσών (query #1: διαθεσιμότητα ανά
 * αίθουσα/κατηγορία/χαμηλό απόθεμα).
 */
public record InventoryFilter(Integer roomId, String category, boolean lowStockOnly,
                              String text, int page, int pageSize) {

    public static final int PAGE_SIZE = 12;

    public static InventoryFilter all() {
        return new InventoryFilter(null, null, false, null, 0, PAGE_SIZE);
    }

    public static InventoryFilter forRoom(Integer roomId) {
        return new InventoryFilter(roomId, null, false, null, 0, PAGE_SIZE);
    }

    public InventoryFilter withPage(int newPage) {
        return new InventoryFilter(roomId, category, lowStockOnly, text, Math.max(0, newPage), pageSize);
    }
}
