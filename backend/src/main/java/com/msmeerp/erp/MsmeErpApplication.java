package com.msmeerp.erp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

// EnableScheduling is for MissingPunchOutJob - without it, @Scheduled
// methods are silently never invoked, not an error at startup.
@EnableScheduling
@SpringBootApplication
public class MsmeErpApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsmeErpApplication.class, args);
    }
}
