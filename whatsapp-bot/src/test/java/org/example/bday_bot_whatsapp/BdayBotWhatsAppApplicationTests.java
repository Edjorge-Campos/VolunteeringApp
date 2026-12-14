package org.example.bday_bot_whatsapp;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "app.firebase.enabled=false",
        "app.birthdays.source=none",
        "spring.datasource.url=jdbc:h2:mem:bdaytest;DB_CLOSE_DELAY=-1"
})
class BdayBotWhatsAppApplicationTests {

    @Test
    void contextLoads() {
    }

}
