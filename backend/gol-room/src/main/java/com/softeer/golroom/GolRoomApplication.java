package com.softeer.golroom;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class GolRoomApplication {

    public static void main(String[] args) {
        SpringApplication.run(GolRoomApplication.class, args);
    }

}