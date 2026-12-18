# AI Assistant Service

This service exposes an authenticated REST API that calls the TicketFlow MCP
tool server. In Docker Compose, it connects to
`http://mcp-tool-server:8090/mcp` on the internal `mcp-private` network and
publishes port `8091` to the host. Compose waits for the MCP server's actuator
health check before starting this service.

The assistant REST API requires a valid TicketFlow Keycloak bearer token. The
service validates the token and forwards it to the MCP server so booking tools
operate only on the authenticated caller's own bookings. The Telegram webhook
uses Telegram's configured secret header instead; unlinked conversations only
receive public-event tools.

Available endpoints:

- `POST /api/v1/assistant/chat` with `{"message":"..."}`: answer natural-language
  questions using the local Ollama model and the available MCP tools.
- `GET /api/v1/assistant/events?text=&category=&city=&limit=`: search public
  events. The optional limit must be from 1 to 50.
- `GET /api/v1/assistant/events/{eventId}`: get a published event.
- `GET /api/v1/assistant/bookings/me`: list the caller's bookings.
- `GET /api/v1/assistant/bookings/{bookingId}/status`: get the caller's
  booking status.
- `POST /api/v1/assistant/telegram/link`: create a one-time Telegram link code
  from an authenticated TicketFlow session. The code expires within five
  minutes or when the access token expires, whichever comes first.
- `DELETE /api/v1/assistant/telegram/link`: revoke the caller's Telegram link.
- `POST /webhooks/telegram`: receive Telegram Bot API updates. The webhook
  requires `X-Telegram-Bot-Api-Secret-Token` and only accepts private text chats.

Set `TELEGRAM_BOT_TOKEN` and a strong random `TELEGRAM_WEBHOOK_SECRET` before
starting the service. Configure Telegram's webhook URL to the public HTTPS
endpoint that forwards to `http://ai-assistant-service:8091/webhooks/telegram`.
Start account linking by calling the authenticated link endpoint, then send
`/link CODE` to the bot. Send `/unlink` to revoke the link from Telegram.
Public-event questions are available without linking; booking data is only
exposed while the verified link's TicketFlow access token remains valid.

Telegram update IDs, link codes, and linked-account tokens are held in memory
and are cleared when the service restarts. This implementation is intended for
a single instance; multi-instance production deployments need shared durable
storage and token renewal/exchange before scaling out.

Start the service and MCP server with:

```powershell
docker compose -f infra\docker-compose.yml up --build ai-assistant-service
```

The direct GET endpoints return the MCP tool's structured result when available.
The chat endpoint uses `llama3.2:latest` by default; this model must be present in
Ollama and support tool calling. In Docker Compose, Ollama must be running on the
Windows host and reachable at `http://host.docker.internal:11434`. Override the
URL and model with `OLLAMA_BASE_URL` and `OLLAMA_MODEL`.
