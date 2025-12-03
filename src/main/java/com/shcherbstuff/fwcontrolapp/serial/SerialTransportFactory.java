package com.shcherbstuff.fwcontrolapp.serial;

public interface SerialTransportFactory {
    SerialTransport create(String portName, int baudRate);
}







