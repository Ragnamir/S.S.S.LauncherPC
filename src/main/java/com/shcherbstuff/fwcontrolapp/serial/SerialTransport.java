package com.shcherbstuff.fwcontrolapp.serial;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public interface SerialTransport extends Closeable {

    void open() throws IOException;

    boolean isOpen();

    InputStream getInputStream() throws IOException;

    OutputStream getOutputStream() throws IOException;

    @Override
    void close() throws IOException;
}







