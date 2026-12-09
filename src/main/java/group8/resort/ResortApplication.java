package group8.resort;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class ResortApplication {
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    public static void main(String[] args) {
        SpringApplication.run(ResortApplication.class, args);
    }

    @Bean
    Clock clock() {
        return Clock.system(BUSINESS_ZONE);
    }
}

