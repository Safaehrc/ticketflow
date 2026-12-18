package com.ticketflow.aiassistant.telegram;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class TelegramClockConfiguration {

    @Bean
    Clock telegramClock() {
        return Clock.systemUTC();
    }
}
