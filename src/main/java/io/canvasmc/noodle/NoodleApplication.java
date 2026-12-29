package io.canvasmc.noodle;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class NoodleApplication {

    static void main(final String[] args) {
        SpringApplication.run(NoodleApplication.class, args);
    }

}
