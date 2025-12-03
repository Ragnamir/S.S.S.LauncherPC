package com.shcherbstuff.fwcontrolapp;

import com.shcherbstuff.fwcontrolapp.config.SerialPortProperties;
import com.shcherbstuff.fwcontrolapp.config.UserProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({SerialPortProperties.class, UserProperties.class})
public class FwControlAppApplication {

    public static void main(String[] args) {
        SpringApplication.run(FwControlAppApplication.class, args);
    }
}


