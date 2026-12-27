package com.ticketflow.aiassistant.telegram;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ticketflow.aiassistant.service.AssistantChatService;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "ticketflow.telegram.webhook-secret=http-test-secret",
        "ticketflow.telegram.bot-token=test-token"
})
@AutoConfigureMockMvc
class TelegramHttpIntegrationTest {

    private static final String WEBHOOK_SECRET = "http-test-secret";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TelegramLinkService telegramLinkService;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AssistantChatService assistantChatService;

    @MockitoBean
    private TelegramBotClient telegramBotClient;

    @BeforeEach
    void clearMocks() {
        org.mockito.Mockito.reset(assistantChatService, telegramBotClient);
    }

    @Test
    void linkEndpointsRequireJwtAndReturnOneTimeCode() throws Exception {
        mockMvc.perform(post("/api/v1/assistant/telegram/link"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/assistant/telegram/link")
                        .with(jwt().jwt(jwt -> jwt
                                .subject("link-user")
                                .tokenValue("link-user-token")
                                .expiresAt(Instant.now().plusSeconds(3_600)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty());
    }

    @Test
    void revokeEndpointOnlyRemovesTheAuthenticatedUsersTelegramLink() throws Exception {
        TelegramLinkService.LinkChallenge bobLink = telegramLinkService.createLink(
                "bob", "bob-token", Instant.now().plusSeconds(3_600));
        telegramLinkService.link(bobLink.code(), 202L);
        TelegramLinkService.LinkChallenge aliceLink = telegramLinkService.createLink(
                "alice", "alice-token", Instant.now().plusSeconds(3_600));
        telegramLinkService.link(aliceLink.code(), 101L);

        mockMvc.perform(delete("/api/v1/assistant/telegram/link")
                        .with(jwt().jwt(jwt -> jwt.subject("alice"))))
                .andExpect(status().isOk());

        org.assertj.core.api.Assertions.assertThat(telegramLinkService.findActiveAccount(101L)).isEmpty();
        org.assertj.core.api.Assertions.assertThat(telegramLinkService.findActiveAccount(202L))
                .get()
                .extracting(TelegramLinkService.LinkedAccount::subject)
                .isEqualTo("bob");
    }

    @Test
    void webhookSecretDeduplicatesUpdatesAndPreservesFrenchUtf8Text() throws Exception {
        when(assistantChatService.chat("Quels événements à Montréal ? 🎵", null))
                .thenReturn("J’ai trouvé un événement à Montréal.");
        String update = """
                {"update_id":100,"message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"text":"Quels événements à Montréal ? 🎵"}}
                """;

        mockMvc.perform(post("/webhooks/telegram")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(assistantChatService, telegramBotClient);

        mockMvc.perform(post("/webhooks/telegram")
                        .header("X-Telegram-Bot-Api-Secret-Token", WEBHOOK_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update))
                .andExpect(status().isOk());
        mockMvc.perform(post("/webhooks/telegram")
                        .header("X-Telegram-Bot-Api-Secret-Token", WEBHOOK_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update))
                .andExpect(status().isOk());

        verify(assistantChatService).chat("Quels événements à Montréal ? 🎵", null);
        verify(telegramBotClient).sendMessage(101L, "J’ai trouvé un événement à Montréal.");
    }

    @Test
    void webhookBodyOver64KiBIsRejectedBeforeAssistantOrTelegramCalls() throws Exception {
        byte[] oversized = new byte[64 * 1024 + 1];

        mockMvc.perform(post("/webhooks/telegram")
                        .header("X-Telegram-Bot-Api-Secret-Token", WEBHOOK_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(oversized))
                .andExpect(status().isPayloadTooLarge());

        verifyNoInteractions(assistantChatService, telegramBotClient);
    }

    @Test
    void nonLinkedBookingRequestIsRefusedWithoutInvokingAssistantOrTools() throws Exception {
        String update = """
                {"update_id":101,"message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"text":"Mes réservations, s’il vous plaît"}}
                """;

        mockMvc.perform(post("/webhooks/telegram")
                        .header("X-Telegram-Bot-Api-Secret-Token", WEBHOOK_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update))
                .andExpect(status().isOk());

        verifyNoInteractions(assistantChatService);
        verify(telegramBotClient).sendMessage(101L,
                "Pour consulter vos réservations ou billets, liez d’abord votre compte TicketFlow "
                        + "depuis une session authentifiée.");
    }

    @Test
    void linkedBookingRequestPassesOnlyTheLinkedJwtToAssistant() throws Exception {
        String linkResponse = mockMvc.perform(post("/api/v1/assistant/telegram/link")
                        .with(jwt().jwt(jwt -> jwt
                                .subject("linked-user")
                                .tokenValue("linked-user-jwt")
                                .expiresAt(Instant.now().plusSeconds(3_600)))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String code = objectMapper.readTree(linkResponse).path("code").asString();
        postUpdate(200L, 303L, "/link " + code).andExpect(status().isOk());
        when(assistantChatService.chat("Mes réservations", "linked-user-jwt"))
                .thenReturn("Une réservation confirmée.");

        postUpdate(201L, 303L, "Mes réservations").andExpect(status().isOk());

        verify(assistantChatService).chat("Mes réservations", "linked-user-jwt");
        verify(telegramBotClient).sendMessage(303L, "Une réservation confirmée.");
    }

    @Test
    void telegramApiFailureIsReturnedAsRetryableWebhookResponse() throws Exception {
        org.mockito.Mockito.doThrow(new TelegramBotClient.TelegramApiException("Telegram unavailable"))
                .when(telegramBotClient).sendMessage(404L, "Je peux uniquement traiter des messages texte.");
        String update = """
                {"update_id":102,"message":{"chat":{"id":404,"type":"private"},
                "from":{"id":404},"photo":[{"file_id":"photo"}]}}
                """;

        mockMvc.perform(post("/webhooks/telegram")
                        .header("X-Telegram-Bot-Api-Secret-Token", WEBHOOK_SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update))
                .andExpect(status().isServiceUnavailable());
    }

    private org.springframework.test.web.servlet.ResultActions postUpdate(long updateId, long userId, String text)
            throws Exception {
        String update = """
                {"update_id":%d,"message":{"chat":{"id":%d,"type":"private"},
                "from":{"id":%d},"text":"%s"}}
                """.formatted(updateId, userId, userId, text);
        return mockMvc.perform(post("/webhooks/telegram")
                .header("X-Telegram-Bot-Api-Secret-Token", WEBHOOK_SECRET)
                .contentType(MediaType.APPLICATION_JSON)
                .content(update));
    }
}
