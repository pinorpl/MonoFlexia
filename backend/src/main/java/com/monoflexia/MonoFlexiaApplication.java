package com.monoflexia;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MonoFlexiaApplication {

    public static void main(String[] args) {
        SpringApplication.run(MonoFlexiaApplication.class, args);
    }
}
