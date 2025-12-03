package com.shcherbstuff.fwcontrolapp.dto;

import java.time.Instant;
import java.util.List;

public record TelemetryResponse(
        int launcherId,
        Instant timestamp,
        int bankDepth,
        int statusFlags,
        boolean connectionOk,
        List<Integer> channels
) {
}







