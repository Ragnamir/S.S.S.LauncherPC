package com.shcherbstuff.fwcontrolapp.serial;

public class DefaultSerialTransportFactory implements SerialTransportFactory {
    @Override
    public SerialTransport create(String portName, int baudRate) {
        return new JSerialCommTransport(portName, baudRate);
    }
}







