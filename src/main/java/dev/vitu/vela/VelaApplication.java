package dev.vitu.vela;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class VelaApplication {

    public static void main(String[] args) {
        SpringApplication.run(VelaApplication.class, args);
    }
}
