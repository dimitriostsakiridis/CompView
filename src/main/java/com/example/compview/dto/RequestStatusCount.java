package com.example.compview.dto;

import com.example.compview.model.RequestStatus;

/** Παρακολούθηση αιτήσεων ανά κατάσταση και υπεύθυνο. */
public record RequestStatusCount(RequestStatus status, String responsible, long requests, long units) {
}
