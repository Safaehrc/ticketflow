# TicketFlow

TicketFlow is an event discovery and ticket booking application built with an
Angular frontend and a set of Spring microservices. It is also a learning
project for distributed application patterns, including service discovery,
centralized configuration, asynchronous messaging, and service-to-service
communication.

The interface is in French. Authentication and role-based access are provided
by Keycloak. Payments and outbound notifications are demonstrations only.

## Application features

| User | Features |
|---|---|
| Visitor | Browse, search, filter, and view published events |
| `CLIENT` | Reserve places, simulate payment, cancel pending reservations, manage a profile, view bookings and QR tickets, review notification history, link a Telegram account |
| `ORGANIZER` | Create and publish events, manage event details and publication status, add categories and venues, look up reservations, validate tickets by code or QR scan |
| `ADMIN` | Use organizer tools; review all bookings, confirm or cancel pending bookings, manage customer profiles, inspect tickets and notification logs, update the demonstration configuration message |
| Authenticated user | Ask the assistant about public events and their own bookings |

### Booking and ticket flow

1. A client selects an event and reserves places. The booking is held in
   `PENDING_PAYMENT` for 15 minutes while capacity is reserved.
2. The client confirms using the local payment simulation. **No real payment
   method is used and no money is charged.**
3. A confirmed booking produces a Kafka event. The ticket service issues
   individual tickets with QR codes, and the notification service records
   simulated notification results.
4. An organizer scans a QR code or enters its code to validate a ticket.

## Architecture

The frontend calls the API gateway at port `8080`. The gateway routes requests
to backend services; Eureka provides service discovery. Services own separate
data stores, and Kafka carries booking events to ticket and notification
consumers.

| Component | Port | Responsibility |
|---|---:|---|
| Angular frontend | 4200 | Public event catalogue and role-based user workspaces |
| API gateway | 8080 | Authenticated entry point and routing to business services |
| Customer service | 8081 | Customer profiles and demonstration configuration message |
| Event service | 8082 | Event catalogue, venues, categories, capacity and event management |
| Booking service | 8083 | Reservations, capacity coordination, booking lifecycle and outbox |
| Notification service | 8084 | Kafka consumer and notification history (simulated delivery) |
| Payment service | 8085 | Local payment simulation; never charges a payment method |
| Ticket service | 8086 | Ticket issuance, history and QR-code validation |
| MCP tool server | 8090 | Private tools for public events and the authenticated user's bookings |
| AI assistant service | 8091 | Authenticated assistant API and optional Telegram integration |
| Config Server | 8888 | Centralized service configuration |
| Eureka discovery server | 8761 | Service registry |
| Kafka | 9092 | Booking event transport |

PostgreSQL databases are provisioned for customer, event, booking, ticket and
notification data. Kafka and its ZooKeeper dependency also use Docker volumes.
The MCP server is internal to the Compose network and does not publish its port
to the host.

### Technology

- Frontend: Angular 21, TypeScript, RxJS
- Backend: Java 21, Spring Boot, Spring Cloud Gateway, Eureka and Config Server
- Data and messaging: PostgreSQL, Spring Data JPA, Apache Kafka
- Security: Keycloak, OAuth 2.0 / JWT, role-based authorization
- Assistant: Spring AI MCP tools with Ollama; optional Telegram Bot API
- Local orchestration: Docker Compose

The root Maven reactor covers the core services declared in `pom.xml`.
`payment-service` and `ticket-service` are standalone Maven projects, and
`notification-service` can be built directly by its own POM. Check the relevant
service POM when building those modules independently.

## Run locally with Docker Compose

### Prerequisites

- Docker Desktop with Docker Compose
- A running Keycloak instance reachable at `http://localhost:8180`
- A Keycloak realm named `ticketflow-realm`, configured with the `CLIENT`,
  `ORGANIZER`, and `ADMIN` roles
- A confidential Keycloak client named `ticketflow-booking-client` for the
  booking service's service-to-service calls

Keycloak is not included in `infra/docker-compose.yml`. Configure the frontend
as a **public** client named `ticketflow-frontend`, enable Standard Flow with
PKCE `S256`, and set `http://localhost:4200/*` as a valid redirect URI and
`http://localhost:4200` as a Web Origin. The [frontend README](frontend/README.md)
contains its local run instructions.

Set the confidential client's secret in the current PowerShell session, then
start the application from the repository root:

```powershell
$env:KEYCLOAK_BOOKING_CLIENT_SECRET = "<secret-from-keycloak>"
docker compose -f infra\docker-compose.yml up --build -d
```

Do not commit the real secret. Alternatively, put it in a root `.env` file
ignored by Git. Docker Compose uses development database credentials by
default; override them with environment variables for any shared environment.

Compose starts the backend and infrastructure, but not the Angular frontend.
In a second PowerShell window, start the frontend:

```powershell
Set-Location frontend
npm ci
npm start
```

Open the application at `http://localhost:4200`. The frontend dev server proxies
`/api` requests to the gateway on port `8080`. Keycloak login, protected
features, and booking flows require the realm and clients to be configured.

### Optional integrations

- **Assistant chat:** the chat endpoint uses the `llama3.2:latest` Ollama model
  by default. Run Ollama on the host, make the model available, and ensure
  Docker can reach it at `http://host.docker.internal:11434`. Configure
  `OLLAMA_BASE_URL` or `OLLAMA_MODEL` to use a different endpoint or model.
- **Telegram:** set `TELEGRAM_BOT_TOKEN` and a strong
  `TELEGRAM_WEBHOOK_SECRET`, then configure Telegram's webhook to reach the
  public HTTPS URL that forwards to the assistant service. Account links,
  access tokens and Telegram update IDs are held in memory and are cleared when
  the service restarts.

Useful local URLs:

| Service | URL |
|---|---|
| Frontend | <http://localhost:4200> |
| API gateway health | <http://localhost:8080/actuator/health> |
| Eureka dashboard | <http://localhost:8761> |
| Config Server health | <http://localhost:8888/actuator/health> |

Stop the containers while retaining database and Kafka data:

```powershell
docker compose -f infra\docker-compose.yml down
```

To delete persisted development data as well, remove the Compose volumes
explicitly with `docker compose -f infra\docker-compose.yml down --volumes`.

## Run and test from source

Build and test the root Maven reactor:

```powershell
.\mvnw.cmd clean verify
```

To run the frontend without Docker, first start the required backend services
and Keycloak, then run:

```powershell
Set-Location frontend
npm ci
npm start
```

Run frontend tests with `npm test -- --watch=false`. For service-specific
instructions, see the README files in the corresponding service directories.

## Repository layout

```text
frontend/                 Angular application
infra/docker-compose.yml  Local multi-service environment
services/                 Spring services and service-specific documentation
pom.xml                   Root Maven reactor
mvnw.cmd                  Maven Wrapper for Windows
```

## License

To be defined.

## Author

**AHAIDOUS Khadija** | [GitHub](https://github.com/kahaidous) ·
[LinkedIn](https://www.linkedin.com/in/khadijaahaidous)
