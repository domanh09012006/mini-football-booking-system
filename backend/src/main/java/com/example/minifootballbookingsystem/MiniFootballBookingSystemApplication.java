package com.example.minifootballbookingsystem;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MiniFootballBookingSystemApplication {

    static {
        // Align JVM default timezone with hibernate.jdbc.time_zone=UTC so wall-clock TIME columns do not shift.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(MiniFootballBookingSystemApplication.class, args);
    }

}
