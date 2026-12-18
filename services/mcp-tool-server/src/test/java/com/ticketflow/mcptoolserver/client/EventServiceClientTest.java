package com.ticketflow.mcptoolserver.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class EventServiceClientTest {

    @Test
    void pageNumberUsesANullableIntegerType() {
        assertEquals(Integer.class,
                EventServiceClient.EventPage.class.getRecordComponents()[1].getType());
    }
}
