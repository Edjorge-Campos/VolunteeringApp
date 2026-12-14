package org.example.bday_bot_whatsapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BdayBotWhatsAppApplication {

    public static void main(String[] args) {
        SpringApplication.run(BdayBotWhatsAppApplication.class, args);
    }
}
