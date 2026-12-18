# AI Assistant Service

This service exposes an authenticated REST API that calls the TicketFlow MCP
tool server. In Docker Compose, it connects to
`http://mcp-tool-server:8090/mcp` on the internal `mcp-private` network and
publishes port `8091` to the host. Compose waits for the MCP server's actuator
health check before starting this service.

Each API request must include a valid TicketFlow Keycloak bearer token. The
service validates the token and forwards that same token to the MCP server so
booking tools operate on the authenticated caller's own bookings.

Available endpoints:

- `POST /api/v1/assistant/chat` with `{"message":"..."}`: answer natural-language
  questions using the local Ollama model and the available MCP tools.
- `GET /api/v1/assistant/events?text=&category=&city=&limit=`: search public
  events. The optional limit must be from 1 to 50.
- `GET /api/v1/assistant/events/{eventId}`: get a published event.
- `GET /api/v1/assistant/bookings/me`: list the caller's bookings.
- `GET /api/v1/assistant/bookings/{bookingId}/status`: get the caller's
  booking status.

Start the service and MCP server with:

```powershell
docker compose -f infra\docker-compose.yml up --build ai-assistant-service
```

The direct GET endpoints return the MCP tool's structured result when available.
The chat endpoint uses `llama3.2:latest` by default; this model must be present in
Ollama and support tool calling. In Docker Compose, Ollama must be running on the
Windows host and reachable at `http://host.docker.internal:11434`. Override the
URL and model with `OLLAMA_BASE_URL` and `OLLAMA_MODEL`.
