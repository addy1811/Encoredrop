package com.encoredrop.waitingroom.dto;

public record AdmissionStatusResponse(
        String eventId,
        String userId,
        boolean admitted,
        Long position,
        String admissionToken,
        Long tokenExpiresInSeconds
) {
}
 