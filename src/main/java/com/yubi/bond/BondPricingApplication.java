package com.yubi.bond;

import com.yubi.bond.domain.SampleRunner;
import java.util.Arrays;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BondPricingApplication {

    public static void main(String[] args) {
        if (Arrays.asList(args).contains("--demo")) {
            SampleRunner.main(args); // prints sample valuations and exits, no web server
            return;
        }
        SpringApplication.run(BondPricingApplication.class, args);
    }
}
