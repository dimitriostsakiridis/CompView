package com.example.compview.dto;

/** Δείκτες της σελίδας αποθεμάτων: τύποι, μονάδες, χαμηλό απόθεμα, εξαντλημένα. */
public record InventoryStats(long componentTypes, long units, long lowStock, long outOfStock) {
}
