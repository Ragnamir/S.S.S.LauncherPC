package com.shcherbstuff.fwcontrolapp.dto;

import java.time.Instant;
import java.util.List;

public record ProgramResponse(
        Long id,
        String name,
        String description,
        String createdBy,
        Instant createdAt,
        String audioFilename,
        String audioContentType,
        boolean hasAudio,
        List<ProgramStepView> steps
) {

    public record ProgramStepView(
            Long id,
            Long launcherId,
            int channelIndex,
            long offsetMillis,
            String label
    ) {
    }
}







