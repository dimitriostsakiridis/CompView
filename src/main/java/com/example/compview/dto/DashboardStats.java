package com.example.compview.dto;

import java.util.List;

/** Δείκτες (KPIs) του Dashboard για την επιλεγμένη αίθουσα ή για όλες. */
public record DashboardStats(long totalComponents, long totalUnits, long pendingRequests,
                             long lowStockCount, long totalLabs, List<RoomStock> roomDistribution) {
}
