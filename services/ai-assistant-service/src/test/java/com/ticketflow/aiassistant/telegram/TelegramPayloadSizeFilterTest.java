package com.ticketflow.aiassistant.telegram;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TelegramPayloadSizeFilterTest {

    private final TelegramPayloadSizeFilter filter = new TelegramPayloadSizeFilter();

    @Test
    void rejectsPayloadsOver64KiBBeforeControllerDispatch() throws Exception {
        MockHttpServletRequest request = request();
        request.setContent(new byte[64 * 1024 + 1]);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(413, response.getStatus());
        verifyNoInteractions(chain);
    }

    @Test
    void replaysBoundedRequestBodyForTheController() throws Exception {
        MockHttpServletRequest request = request();
        request.setContent("{\"update_id\":1}".getBytes(StandardCharsets.UTF_8));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (wrappedRequest, wrappedResponse) -> {
            HttpServletRequest replayed = (HttpServletRequest) wrappedRequest;
            assertEquals("{\"update_id\":1}", new String(
                    replayed.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
        });
    }

    private static MockHttpServletRequest request() {
        return new MockHttpServletRequest("POST", "/webhooks/telegram");
    }
}
