package com.shcherbstuff.fwcontrolapp.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

public class FireRequest {

    private Long programId;

    @NotNull
    private List<@Min(0) @Max(255) Integer> channelMask = new ArrayList<>();

    @Size(max = 64)
    private String operatorId;

    public Long getProgramId() {
        return programId;
    }

    public void setProgramId(Long programId) {
        this.programId = programId;
    }

    public List<Integer> getChannelMask() {
        return channelMask;
    }

    public void setChannelMask(List<Integer> channelMask) {
        this.channelMask = channelMask;
    }

    public String getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(String operatorId) {
        this.operatorId = operatorId;
    }
}







