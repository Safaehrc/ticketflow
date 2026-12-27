# MCP Tool Server

The MCP Streamable HTTP endpoint listens on port `8090` at `/mcp`. In Docker
Compose it is attached to both `mcp-private` and `ticketflow-net`, but has no
host-published port. `event-service` and `booking-service` join `mcp-private`
so the MCP server can call their APIs; `ticketflow-net` provides access to
Keycloak running on the Windows host.

The unauthenticated health check is available at `/actuator/health`; the MCP
protocol itself is served at `/mcp` and requires a valid bearer token.
Compose probes the health endpoint before starting `ai-assistant-service`.

The server requires a Keycloak bearer token for MCP requests. Booking tools
forward that exact token to `booking-service`; the server does not accept a
customer identifier or subject as a tool argument. Booking responses are
filtered to public fields, and `get_booking_status` additionally checks the
booking subject against the authenticated token subject.

Available tools:

- `search_public_events`: published events only; optional text, category, city,
  and a result limit from 1 to 50.
- `get_public_event`: published event details only.
- `get_my_bookings`: bookings for the authenticated subject.
- `get_booking_status`: a booking owned by the authenticated subject.

For local development, set `KEYCLOAK_JWK_SET_URI` and the backend URLs as
needed, then run the module with Maven. In Compose, `KEYCLOAK_JWK_SET_URI`
points to the Windows host through `172.20.0.1:8180`; update that address if
the WSL host gateway changes. Compose also requires
`KEYCLOAK_BOOKING_CLIENT_SECRET` for `booking-service`; set it in the shell or
the ignored root `.env` file. The Compose profile resolves Keycloak at
`http://host.docker.internal:8180` for other services; the token issuer may
still be `http://localhost:8180`.
To run it in Compose:

```powershell
docker compose -f infra\docker-compose.yml up --build mcp-tool-server
```
