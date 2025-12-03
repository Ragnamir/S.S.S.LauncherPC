package com.shcherbstuff.fwcontrolapp.config;

import com.shcherbstuff.fwcontrolapp.serial.DefaultSerialTransportFactory;
import com.shcherbstuff.fwcontrolapp.serial.SerialTransportFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SerialConfiguration {

    @Bean
    public SerialTransportFactory serialTransportFactory() {
        return new DefaultSerialTransportFactory();
    }
}







