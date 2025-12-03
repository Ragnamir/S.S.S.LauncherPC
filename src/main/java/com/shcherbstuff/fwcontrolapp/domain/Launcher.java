package com.shcherbstuff.fwcontrolapp.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "launchers", uniqueConstraints = {
        @UniqueConstraint(name = "uk_launcher_name", columnNames = "name")
})
public class Launcher {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String name;

    @Column(length = 512)
    private String description;

    @Column(nullable = false)
    private int bankDepth;

    @Column(name = "rf_channel", nullable = false)
    private int rfChannel;

    @Column(name = "tx_address", nullable = false, columnDefinition = "VARBINARY(5)")
    private byte[] txAddress;

    @Column(name = "rx_address", nullable = false, columnDefinition = "VARBINARY(5)")
    private byte[] rxAddress;

    @Column(name = "crypt_key1", nullable = false, columnDefinition = "VARBINARY(4)")
    private byte[] cryptKey1;

    @Column(name = "crypt_key2", nullable = false, columnDefinition = "VARBINARY(4)")
    private byte[] cryptKey2;

    @Lob
    @Column(name = "notes")
    private String notes;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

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

    public int getRfChannel() {
        return rfChannel;
    }

    public void setRfChannel(int rfChannel) {
        this.rfChannel = rfChannel;
    }

    public byte[] getTxAddress() {
        return txAddress;
    }

    public void setTxAddress(byte[] txAddress) {
        this.txAddress = txAddress;
    }

    public byte[] getRxAddress() {
        return rxAddress;
    }

    public void setRxAddress(byte[] rxAddress) {
        this.rxAddress = rxAddress;
    }

    public byte[] getCryptKey1() {
        return cryptKey1;
    }

    public void setCryptKey1(byte[] cryptKey1) {
        this.cryptKey1 = cryptKey1;
    }

    public byte[] getCryptKey2() {
        return cryptKey2;
    }

    public void setCryptKey2(byte[] cryptKey2) {
        this.cryptKey2 = cryptKey2;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}


