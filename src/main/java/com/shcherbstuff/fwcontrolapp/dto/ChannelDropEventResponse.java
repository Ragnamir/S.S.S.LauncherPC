package com.shcherbstuff.fwcontrolapp.dto;

import java.time.Instant;

public record ChannelDropEventResponse(
        Long id,
        Long programId,
        Long launcherId,
        int channelIndex,
        Instant detectedAt,
        boolean firstOccurrence,
        boolean resolved,
        Instant resolvedAt
) {
}







