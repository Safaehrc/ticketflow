# AI Assistant Service

This service runs a Spring AI MCP client for the TicketFlow MCP tool server.
In Docker Compose, it connects to `http://mcp-tool-server:8090/mcp` on the
internal `mcp-private` network. It does not expose a host port.
Spring AI combines the configured base URL `http://mcp-tool-server:8090` with
the `/mcp` endpoint. Compose waits for the MCP server's actuator health check
before starting this client; the check allows 45 seconds for initial startup.

The MCP client sends `Authorization: Bearer <token>` on its MCP requests.
Set `MCP_BEARER_TOKEN` to a valid Keycloak access token before starting
Compose, for example in the ignored root `.env` file. The token must be issued
for the TicketFlow realm and remain valid while the client is in use. After
renewing an expired token, restart this service so it loads the new value. Do
not commit the token.

Start the client and MCP server with:

```powershell
docker compose -f infra\docker-compose.yml up --build ai-assistant-service
```

The service is a connection-only MCP client. An LLM provider and a user-facing
assistant API are intentionally not configured yet.
