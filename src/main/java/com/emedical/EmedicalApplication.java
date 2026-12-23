package com.emedical;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class EmedicalApplication {

    public static void main(String[] args) {
        SpringApplication.run(EmedicalApplication.class, args);
    }
}
