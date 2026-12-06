package com.example.compview.dto;

/**
 * Τα νούμερα των tabs του Requests &amp; Movements.
 * Incoming/Shortage μετράνε μόνο PENDING, γιατί αυτά θέλουν ενέργεια.
 *
 * @param all      όλα (ή μόνο της αίθουσας του καθηγητή, όταν έχει εφαρμοστεί scope)
 * @param incoming εκκρεμή με recipient τον χρήστη
 * @param sent     όσα έστειλε ο χρήστης
 * @param shortage εκκρεμή UNIVERSITY_SHORTAGE
 */
public record RequestTabCounts(long all, long incoming, long sent, long shortage) {
}
