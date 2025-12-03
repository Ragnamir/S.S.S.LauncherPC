package com.shcherbstuff.fwcontrolapp.dto;

import com.shcherbstuff.fwcontrolapp.domain.LaunchEventType;

import java.time.Instant;

public record LaunchEventResponse(
        Long id,
        Long programId,
        Long launcherId,
        LaunchEventType eventType,
        Instant occurredAt,
        String operatorId
) {
}







