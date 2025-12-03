package com.shcherbstuff.fwcontrolapp.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public class LauncherRequest {

    @NotBlank
    @Size(max = 64)
    private String name;

    @Size(max = 512)
    private String description;

    @Min(1)
    @Max(8)
    private int bankDepth;

    @Min(0)
    @Max(125)
    @NotNull
    private Integer rfChannel;

    @NotNull
    @Size(min = 5, max = 5)
    private List<Integer> txAddress;

    @NotNull
    @Size(min = 5, max = 5)
    private List<Integer> rxAddress;

    @NotNull
    @Size(min = 4, max = 4)
    private List<Integer> cryptKey1;

    @NotNull
    @Size(min = 4, max = 4)
    private List<Integer> cryptKey2;

    @Size(max = 4096)
    private String notes;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public int getBankDepth() {
        return bankDepth;
    }

    public void setBankDepth(int bankDepth) {
        this.bankDepth = bankDepth;
    }

    public Integer getRfChannel() {
        return rfChannel;
    }

    public void setRfChannel(Integer rfChannel) {
        this.rfChannel = rfChannel;
    }

    public List<Integer> getTxAddress() {
        return txAddress;
    }

    public void setTxAddress(List<Integer> txAddress) {
        this.txAddress = txAddress;
    }

    public List<Integer> getRxAddress() {
        return rxAddress;
    }

    public void setRxAddress(List<Integer> rxAddress) {
        this.rxAddress = rxAddress;
    }

    public List<Integer> getCryptKey1() {
        return cryptKey1;
    }

    public void setCryptKey1(List<Integer> cryptKey1) {
        this.cryptKey1 = cryptKey1;
    }

    public List<Integer> getCryptKey2() {
        return cryptKey2;
    }

    public void setCryptKey2(List<Integer> cryptKey2) {
        this.cryptKey2 = cryptKey2;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}


