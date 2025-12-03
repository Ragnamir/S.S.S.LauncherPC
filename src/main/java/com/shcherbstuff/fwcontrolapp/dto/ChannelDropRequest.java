package com.shcherbstuff.fwcontrolapp.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class ChannelDropRequest {

    @NotNull
    private Long launcherId;

    @Min(0)
    private int channelIndex;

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
}







