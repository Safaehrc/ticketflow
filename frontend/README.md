# TicketFlow frontend

Single-page Angular application for discovering events, reserving tickets, and role-based access to client, organizer, and administrator tools.

## Run locally

1. Start the backend services, API gateway (`http://localhost:8080`), and Keycloak (`http://localhost:8180`).
2. In Keycloak, create a **public** client with ID `ticketflow-frontend`. Enable Standard Flow and use PKCE with `S256`; do not configure a client secret.
3. Add `http://localhost:4200/*` as a valid redirect URI and `http://localhost:4200` as a Web Origin for the client.
4. From this directory, run `npm install` and `npm start`.

The Angular development server proxies `/api` requests to the API gateway on port 8080. The API and Keycloak defaults can be changed in `src/environments/environment.ts`. Only public client settings belong in that file; never add a client secret to a browser application. Production hosting must also reverse-proxy `/api` to the gateway.

## Booking behavior

Creating a booking reserves capacity and puts the booking in `PENDING_PAYMENT` for 15 minutes. The payment flow is a **local educational simulation only**: it never charges a real payment method, the backend reads the price from the user's own booking, and the UI cannot submit a fake amount or payment result. After the simulation, the booking service confirms the reservation and emits the event used to issue its ticket.

## Role-based features and backend coverage

The UI reads the Keycloak `realm_access.roles` claim, matching the role mapping used by the Spring services. Angular route guards and hidden navigation improve the user experience; backend authorization remains authoritative.

| Role | Frontend features wired to backend |
|---|---|
| Public | Browse, search and filter published events; view event details |
| `CLIENT` | Create bookings, simulate payment, cancel pending bookings, view own bookings, update own profile, view own tickets and notification history, link/unlink Telegram |
| `ORGANIZER` | Create and publish events using existing categories and venues; look up a booking by reference |
| `ADMIN` | View published events and all reservations; search reservations; create/update/delete customer profiles; view all tickets and notification logs; view and update the demo config message; look up bookings and confirm/cancel pending bookings |
| Any authenticated role | Use the assistant chat backed by the assistant API |

The frontend is wired to the user-facing event, booking, customer, payment, ticket, notification, assistant, Telegram-link, and admin config endpoints. Some backend operations are deliberately not presented as UI features: event capacity reserve/release is invoked as part of booking, and the MCP server is internal. The backend does not currently expose event edit/delete, so the UI does not offer those actions. The demo configuration message is editable in memory by administrators. Admin-created customer profiles are not linked to Keycloak accounts because the backend has no linking operation.
