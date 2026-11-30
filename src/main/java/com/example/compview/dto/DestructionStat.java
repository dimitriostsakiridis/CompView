package com.example.compview.dto;

import java.time.LocalDate;

/** Συγκεντρωτικό στατιστικό καταστροφών ({@code DESTRUCTION}) ανά αίθουσα και ημερομηνία. */
public record DestructionStat(String roomCode, LocalDate date, long units, long requests) {
}
