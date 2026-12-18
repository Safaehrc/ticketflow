package com.ticketflow.aiassistant.telegram;

import com.ticketflow.aiassistant.client.McpToolCallException;
import com.ticketflow.aiassistant.service.AssistantChatService;
import com.ticketflow.aiassistant.telegram.TelegramLinkService.LinkResult;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.tool.execution.ToolExecutionException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

@Service
public class TelegramWebhookService {

    private static final int MAX_MESSAGE_CHARS = 4_000;
    private static final String UNAVAILABLE =
            "L’assistant TicketFlow est momentanément indisponible. Réessayez plus tard.";
    private static final String LINK_REQUIRED =
            "Pour consulter vos réservations ou billets, liez d’abord votre compte TicketFlow "
                    + "depuis une session authentifiée.";

    private final TelegramBotClient telegramBotClient;
    private final TelegramLinkService telegramLinkService;
    private final AssistantChatService assistantChatService;

    public TelegramWebhookService(
            TelegramBotClient telegramBotClient,
            TelegramLinkService telegramLinkService,
            AssistantChatService assistantChatService) {
        this.telegramBotClient = telegramBotClient;
        this.telegramLinkService = telegramLinkService;
        this.assistantChatService = assistantChatService;
    }

    public void process(JsonNode update) {
        JsonNode message = update.path("message");
        JsonNode chat = message.path("chat");
        JsonNode sender = message.path("from");
        long chatId = positiveLong(chat.path("id"));
        long telegramUserId = positiveLong(sender.path("id"));
        if (chatId < 1 || telegramUserId < 1) {
            return;
        }

        if (!"private".equals(chat.path("type").asString())
                || chatId != telegramUserId
                || sender.path("is_bot").asBoolean(false)) {
            return;
        }

        JsonNode textNode = message.path("text");
        if (!textNode.isString()) {
            telegramBotClient.sendMessage(chatId, "Je peux uniquement traiter des messages texte.");
            return;
        }
        String text = textNode.asString();
        if (text.length() > MAX_MESSAGE_CHARS) {
            telegramBotClient.sendMessage(chatId, "Votre message est trop long. Limite : 4 000 caractères.");
            return;
        }

        String reply = commandReply(text, telegramUserId);
        if (reply == null) {
            reply = chatReply(text, telegramUserId);
        }
        telegramBotClient.sendMessage(chatId, limitReply(reply));
    }

    private String commandReply(String text, long telegramUserId) {
        String trimmed = text.trim();
        if (!trimmed.startsWith("/")) {
            return null;
        }
        String[] parts = trimmed.split("\\s+", 3);
        String command = parts[0].substring(1).split("@", 2)[0].toLowerCase(Locale.ROOT);
        return switch (command) {
            case "start" -> "Bonjour ! Je peux répondre aux questions sur les événements publics. "
                    + "Pour consulter vos réservations, liez votre compte TicketFlow depuis une session "
                    + "authentifiée, puis envoyez /link CODE. Utilisez /unlink pour révoquer cette liaison.";
            case "link" -> linkReply(parts, telegramUserId);
            case "unlink" -> telegramLinkService.unlinkTelegramUser(telegramUserId)
                    ? "Votre compte TicketFlow est délié de Telegram."
                    : "Aucun compte TicketFlow n’est lié à cette conversation.";
            default -> "Commande inconnue. Envoyez /start pour obtenir de l’aide.";
        };
    }

    private String linkReply(String[] parts, long telegramUserId) {
        if (parts.length != 2) {
            return "Format attendu : /link CODE. Générez d’abord un code depuis votre session TicketFlow.";
        }
        return switch (telegramLinkService.link(parts[1], telegramUserId)) {
            case LINKED -> "Votre compte TicketFlow est lié. Les données personnelles restent protégées par "
                    + "la durée de validité de votre session.";
            case ALREADY_LINKED -> "Cette conversation est déjà liée à un autre compte TicketFlow. "
                    + "Déliez-la d’abord avec /unlink.";
            case INVALID_CODE -> "Code invalide ou expiré. Générez un nouveau code depuis TicketFlow.";
        };
    }

    private String chatReply(String text, long telegramUserId) {
        Optional<TelegramLinkService.LinkedAccount> linked =
                telegramLinkService.findActiveAccount(telegramUserId);
        if (linked.isEmpty() && isPersonalDataRequest(text)) {
            return LINK_REQUIRED;
        }
        String token = linked.map(TelegramLinkService.LinkedAccount::bearerToken).orElse(null);
        try {
            return assistantChatService.chat(text, token);
        } catch (McpToolCallException | NonTransientAiException | ToolExecutionException
                 | RestClientException exception) {
            return UNAVAILABLE;
        }
    }

    private static boolean isPersonalDataRequest(String text) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
        return normalized.matches("(?s).*\\b("
                + "mes\\s+(reservations?|billets?|tickets?)"
                + "|ma\\s+reservation"
                + "|mon\\s+(billet|ticket)"
                + "|my\\s+(bookings?|reservations?|tickets?)"
                + "|our\\s+(bookings?|reservations?|tickets?)"
                + "|(?:status|statut).{0,30}(?:booking|reservation|ticket|billet)"
                + "|(?:booking|reservation|ticket|billet).{0,30}(?:status|statut)"
                + ")\\b.*");
    }

    private static long positiveLong(JsonNode node) {
        if (!node.isIntegralNumber() || !node.canConvertToLong()) {
            return -1;
        }
        long value = node.longValue();
        return value > 0 ? value : -1;
    }

    private static String limitReply(String reply) {
        if (reply == null || reply.isBlank()) {
            return "Je n’ai pas pu préparer une réponse. Réessayez avec une autre formulation.";
        }
        if (reply.length() <= MAX_MESSAGE_CHARS) {
            return reply;
        }
        return "La réponse est trop longue pour Telegram. Essayez de préciser votre question.";
    }
}
