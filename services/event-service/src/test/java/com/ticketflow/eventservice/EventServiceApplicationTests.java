package com.ticketflow.eventservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(EventTestSecurityConfiguration.class)
class EventServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}