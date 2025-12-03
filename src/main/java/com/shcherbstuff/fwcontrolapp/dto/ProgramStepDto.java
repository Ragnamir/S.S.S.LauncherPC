package com.shcherbstuff.fwcontrolapp.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ProgramStepDto {

    @NotNull
    private Long launcherId;

    @Min(0)
    private int channelIndex;

    @Min(0)
    private long offsetMillis;

    @Size(max = 128)
    private String label;

    public Long getLauncherId() {
        return launcherId;
    }

    public void setLauncherId(Long launcherId) {
        this.launcherId = launcherId;
    }

    public int getChannelIndex() {
        return channelIndex;
    }

    public void setChannelIndex(int channelIndex) {
        this.channelIndex = channelIndex;
    }

    public long getOffsetMillis() {
        return offsetMillis;
    }

    public void setOffsetMillis(long offsetMillis) {
        this.offsetMillis = offsetMillis;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }
}







