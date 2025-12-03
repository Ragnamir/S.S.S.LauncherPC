package com.shcherbstuff.fwcontrolapp.dto;

import java.util.List;

public record LauncherResponse(
        Long id,
        String name,
        String description,
        int bankDepth,
        int rfChannel,
        List<Integer> txAddress,
        List<Integer> rxAddress,
        List<Integer> cryptKey1,
        List<Integer> cryptKey2,
        String notes
) {
}


