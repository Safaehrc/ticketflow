package com.ticketflow.aiassistant.telegram;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ticketflow.aiassistant.client.McpToolCallException;
import com.ticketflow.aiassistant.service.AssistantChatService;
import java.util.Optional;
import org.springframework.ai.retry.NonTransientAiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class TelegramWebhookServiceTest {

    @Mock
    private TelegramBotClient botClient;

    @Mock
    private TelegramLinkService linkService;

    @Mock
    private AssistantChatService chatService;

    private TelegramWebhookService webhookService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        webhookService = new TelegramWebhookService(botClient, linkService, chatService);
        objectMapper = new ObjectMapper();
    }

    @Test
    void allowsPublicChatWithoutTreatingTelegramIdAsAnIdentity() throws Exception {
        when(linkService.findActiveAccount(101L)).thenReturn(Optional.empty());
        when(chatService.chat("Quels événements à Paris ?", null)).thenReturn("Événements publics.");

        webhookService.process(objectMapper.readTree("""
                {"message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"text":"Quels événements à Paris ?"}}
                """));

        verify(chatService).chat("Quels événements à Paris ?", null);
        verify(botClient).sendMessage(101L, "Événements publics.");
    }

    @Test
    void forwardsOnlyTheVerifiedLinkedSessionToken() throws Exception {
        when(linkService.findActiveAccount(101L)).thenReturn(Optional.of(
                new TelegramLinkService.LinkedAccount("ticketflow-user", "linked-session-token",
                        java.time.Instant.parse("2026-12-18T15:00:00Z"))));
        when(chatService.chat("Mes réservations", "linked-session-token")).thenReturn("Une réservation.");

        webhookService.process(objectMapper.readTree("""
                {"message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"text":"Mes réservations"}}
                """));

        verify(chatService).chat("Mes réservations", "linked-session-token");
        verify(botClient).sendMessage(101L, "Une réservation.");
    }

    @Test
    void blocksPersonalDataRequestsBeforeCallingTheAssistantWhenNoLinkExists() throws Exception {
        when(linkService.findActiveAccount(101L)).thenReturn(Optional.empty());

        webhookService.process(objectMapper.readTree("""
                {"message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"text":"Peux-tu afficher mes réservations ?"}}
                """));

        verifyNoInteractions(chatService);
        verify(botClient).sendMessage(101L,
                "Pour consulter vos réservations ou billets, liez d’abord votre compte TicketFlow "
                        + "depuis une session authentifiée.");
    }

    @Test
    void blocksPersonalDataRequestsAfterTheLinkedAccessTokenExpires() throws Exception {
        when(linkService.findActiveAccount(101L)).thenReturn(Optional.empty());

        webhookService.process(objectMapper.readTree("""
                {"message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"text":"What are my bookings?"}}
                """));

        verifyNoInteractions(chatService);
        verify(botClient).sendMessage(101L,
                "Pour consulter vos réservations ou billets, liez d’abord votre compte TicketFlow "
                        + "depuis une session authentifiée.");
    }

    @Test
    void blocksBookingStatusLookupWithoutAnActiveLink() throws Exception {
        when(linkService.findActiveAccount(101L)).thenReturn(Optional.empty());

        webhookService.process(objectMapper.readTree("""
                {"message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"text":"Quel est le statut de la réservation 42 ?"}}
                """));

        verifyNoInteractions(chatService);
        verify(botClient).sendMessage(101L,
                "Pour consulter vos réservations ou billets, liez d’abord votre compte TicketFlow "
                        + "depuis une session authentifiée.");
    }

    @Test
    void doesNotReplyToGroupMessagesOrCallTheAssistant() throws Exception {
        webhookService.process(objectMapper.readTree("""
                {"message":{"chat":{"id":-1001,"type":"group"},
                "from":{"id":101},"text":"Quels événements ?"}}
                """));

        verifyNoInteractions(chatService, botClient, linkService);
    }

    @Test
    void acknowledgesUnsupportedMessageTypesWithoutCallingTheAssistant() throws Exception {
        webhookService.process(objectMapper.readTree("""
                {"message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"photo":[{"file_id":"photo"}]}}
                """));

        verifyNoInteractions(chatService, linkService);
        verify(botClient).sendMessage(101L, "Je peux uniquement traiter des messages texte.");
    }

    @Test
    void acknowledgesEditedMessagesWithoutCallingExternalServices() throws Exception {
        webhookService.process(objectMapper.readTree("""
                {"edited_message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"text":"Modification"}}
                """));

        verifyNoInteractions(chatService, linkService, botClient);
    }

    @Test
    void telegramUnlinkCommandRevokesTheUserLink() throws Exception {
        when(linkService.unlinkTelegramUser(101L)).thenReturn(true);

        webhookService.process(objectMapper.readTree("""
                {"message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"text":"/unlink"}}
                """));

        verify(linkService).unlinkTelegramUser(101L);
        verify(botClient).sendMessage(101L, "Votre compte TicketFlow est délié de Telegram.");
        verifyNoInteractions(chatService);
    }

    @Test
    void preservesFrenchUtf8TextAcrossTheAssistantAndTelegramReply() throws Exception {
        String question = "Quels événements à Montréal ? 🎵";
        String answer = "J’ai trouvé un événement à Montréal.";
        when(linkService.findActiveAccount(101L)).thenReturn(Optional.empty());
        when(chatService.chat(question, null)).thenReturn(answer);

        webhookService.process(objectMapper.readTree("""
                {"message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"text":"Quels événements à Montréal ? 🎵"}}
                """));

        verify(chatService).chat(question, null);
        verify(botClient).sendMessage(101L, answer);
    }

    @Test
    void returnsAControlledReplyWhenMcpIsUnavailable() throws Exception {
        when(linkService.findActiveAccount(101L)).thenReturn(Optional.empty());
        when(chatService.chat("Quels événements ?", null))
                .thenThrow(new McpToolCallException("search_public_events", "MCP unavailable"));

        webhookService.process(objectMapper.readTree("""
                {"message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"text":"Quels événements ?"}}
                """));

        verify(botClient).sendMessage(101L,
                "L’assistant TicketFlow est momentanément indisponible. Réessayez plus tard.");
    }

    @Test
    void returnsAControlledReplyWhenTheModelIsUnavailable() throws Exception {
        when(linkService.findActiveAccount(101L)).thenReturn(Optional.empty());
        when(chatService.chat("Bonjour", null)).thenThrow(new NonTransientAiException("Ollama unavailable"));

        webhookService.process(objectMapper.readTree("""
                {"message":{"chat":{"id":101,"type":"private"},
                "from":{"id":101},"text":"Bonjour"}}
                """));

        verify(botClient).sendMessage(101L,
                "L’assistant TicketFlow est momentanément indisponible. Réessayez plus tard.");
    }
}
