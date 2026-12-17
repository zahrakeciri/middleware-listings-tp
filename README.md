# Spring Boot TP1 + TP2 (AI) — listings API

Zahra Keciri and Celia (pair work)

## What we built

This project is a classifieds API. Sellers can post listings and anyone can read them.
It uses Spring Boot 4 with PostgreSQL and Liquibase.

The subject of the module is middleware: the software layer between the clients and the data.
It receives requests, checks who is calling, applies the business rules, talks to other systems
and answers in an agreed format. This README explains how our project does each of these jobs.

We did all the core steps: 1, 2a to 2e, 3, 5, 6a, 6b and 8.
We also did the bonus steps 4 (XML), 7 (geolocation) and 9 (distance search).

For TP2 we chose the AI subject. It is on the branch `tp2-ia` and it is explained in the section
[TP2 — AI layer](#tp2--ai-layer-mcp-server) at the end of this file.
The branch `main` keeps TP1 alone.

## How to run

```bash
docker compose up -d --build
curl http://localhost:8080/actuator/health        # {"status":"UP"}
```

The tests are in the `bruno` folder. Run `Setup - accounts` first.
Then run one step folder at a time:

```bash
cd bruno
npx @usebruno/cli run "Setup - accounts" --env local
npx @usebruno/cli run "Step 2a - Create" --env local
```

To run all the tests at once: `npx @usebruno/cli run --env local`.

To start again with an empty database:
`docker compose down -v` and then `docker compose up -d --build`.

## Architecture

```mermaid
flowchart LR
    client["Client<br/>curl, Bruno, Swagger"] -->|HTTP| security["Security filter<br/>who are you?"]
    security --> controller["Controller<br/>HTTP and DTOs"]
    controller --> service["Service<br/>business rules"]
    service --> repo["Repository<br/>JPA"]
    repo --> db[("PostgreSQL")]
    service --> port["GeocodingPort"]
    port --> nominatim["Nominatim<br/>external service"]
```

Each layer has one job and only talks to the next one.

| Layer | Package | Job |
|---|---|---|
| Security | `config` | authenticates the caller before any of our code runs |
| Web | `web` | reads the request, validates it, chooses the status code and the format |
| Application | `application` | the rules: who owns what, who can see what |
| Domain | `domain` | the entities and the repositories |
| Infrastructure | `infrastructure` | the code that talks to an external system |

The benefit is that a rule is written in one place. TP2 shows it: we added a second way to call the API
(an AI client) and it reuses the same service, so it obeys the same rules.

### What happens on one request

`PUT /listings/12` with a login goes through these stages. Each one can stop the request.

1. The security filter checks the email and the password. If they are wrong: **401**.
2. Spring picks the controller method from the URL, the verb and `?version=`. Unknown version: **400**.
3. The JSON (or XML) body becomes a DTO. Unreadable body: **400**. Invalid field: **422**.
4. The service loads the listing. Not found, or hidden from this caller: **404**.
5. The service checks the owner. Someone else: **403**.
6. The change is saved in a transaction and a DTO is sent back: **200**.

## Main middleware concepts

### A contract over HTTP

Clients do not know our Java classes or our tables. They only know the contract:
URLs, verbs, status codes and message formats. This is what makes the two sides independent.

- The URL names a resource (`/listings/12`) and the verb names the action.
- `GET`, `PUT` and `DELETE` are idempotent: sending them twice leaves the same state as once.
  `POST` creates a new listing every time.
- A creation answers 201 with a `Location` header. A deletion answers 204 with no body.
- The contract is described with OpenAPI, so it can be read without reading our code.
  Swagger UI is at `/swagger-ui.html`.

### Stateless authentication and authorization

These are two different questions.

- **Authentication** (who are you?) is HTTP Basic. The client sends the email and the password
  with every request. The server keeps no session and no cookie, so any instance of the API
  could answer any request.
- **Authorization** (what can you do?) has two levels. The security filter checks the role
  (writing needs `SELLER`). The service checks the owner of the listing, because a URL rule
  cannot know who owns listing 12.

Passwords are stored as BCrypt hashes, never in clear text.
Basic only encodes the password, it does not encrypt it. In production it would need HTTPS.

### Separate messages from stored data (DTOs)

The entity is our internal model. The DTO is the message that crosses the network.
Because they are separate, a client cannot set `id`, `owner` or `creationDate`,
the password hash is never sent out, and V1 and V2 can show different fields of the same row.

### One format for errors

Errors are problem details (RFC 9457), with the content type `application/problem+json`:

```json
{"detail":"Listing 999999 not found","instance":"/listings/999999","status":404,"title":"Not Found"}
```

One class, `GlobalExceptionHandler`, turns Java exceptions into these answers.
A client can handle all of them the same way.

- 400 when the body or a parameter is wrong
- 401 when there is no login or a wrong password (answered by the security filter, with no body)
- 403 when the user is not the owner
- 404 when the listing does not exist or is hidden
- 409 when the email is already used
- 422 when a field is not valid (the answer has a `fields` map)

A hidden listing gives 404 and not 403 to other users. This way they cannot know it exists.

### Versioning: change the API without breaking clients

Clients already deployed cannot all be updated on the same day, so two versions run together.

- The version is chosen with `?version=V1` or `?version=V2`. Without it the API uses V1.
- An unknown version like `?version=V99` gives 400 with the list `availableVersions`.
- V1 answers have the headers `Deprecation` and `Sunset` to announce that V1 will stop.
- V2 adds `negotiable` for everyone. In V2 the owner also sees `active`, the address and the coordinates.
- A V1 `PUT` never changes the V2 fields, so an old client cannot erase data it does not know.
- The documentation is at `/v3/api-docs/listings-v1` and `/v3/api-docs/listings-v2`.

Example: `curl -u alice@test.org:secret123 "localhost:8080/listings/1?version=V2"`

### Content negotiation (bonus: XML)

The same resource has several representations. `Content-Type` says what the client sends
and `Accept` says what it wants back. The controller does not change: Spring converts the DTO.
JSON is the default. Errors are always JSON.

```bash
curl -u alice@test.org:secret123 -X POST localhost:8080/listings -H "Content-Type: application/xml" -H "Accept: application/xml" -d '<listing><title>Kayak</title><price>500</price><category>SPORTS</category></listing>'
```

### Persistence, transactions and migrations

- **ORM.** JPA maps the classes to tables. We write the queries for search; the rest comes from Spring Data.
- **Transactions.** Service methods are `@Transactional`: the changes of one call are all saved or all cancelled.
  Read methods are marked `readOnly`.
- **Pagination and filters** run in the database, so a normal `GET /listings` never loads the whole table.
  The distance search is the exception (see below).
- **Migrations.** Liquibase owns the schema and applies the changes at startup, so every machine
  has the same database. We added `v1.0.2-listing.yaml` (V1 columns) and `v1.1-v2-fields.yaml`
  (V2 columns, which can be empty so the old rows stay valid).
  Migrations only add. We never change a file that is already applied.

### Calling an external service (bonus: geolocation)

A V2 `POST` or `PUT` with a `streetAddress` asks Nominatim for the coordinates.
A remote service can be slow or down, and our API must not fail because of it.

- The service only knows the interface `GeocodingPort`. The HTTP code is in `NominatimGeocodingAdapter`.
  We could change the provider without touching the rules (ports and adapters).
- There is a timeout of 3 seconds, so a slow provider cannot block a request for ever.
- If the call fails, the listing is saved without coordinates and a WARN is logged.
  The feature is degraded but the main job still works.

The call is synchronous: the client waits for it. A message queue would be the next step
to do this work later.

### Distance search (bonus)

`curl "localhost:8080/listings?version=V2&lat=48.86&lng=2.35&radius=5"` (radius in km, closest first).

We compute the distance in Java with the Haversine formula. It is simple and precise enough,
but every listing with coordinates is loaded in memory. With many listings we would filter in SQL first
(bounding box or PostGIS).

### Observability

Middleware runs without anyone watching the code, so it must tell how it behaves.

- `GET /actuator/health` says if the service is up.
- `GET /actuator/metrics/listings.creations` counts the listings created in V1 and V2.
  It starts at 0 after a restart and only goes up when a creation works.
- Logs are written to a shared volume, ready for a monitoring tool.

The `/actuator` routes are public in this lab. In production they should be protected.

### Deployment with containers

`docker-compose.yml` starts three services on one network called `middleware`:
the API (port 8080), PostgreSQL (5435) and Adminer, a database UI (8082).

- Inside the network the API reaches the database by its name, `listings-postgres:5432`.
- The API starts only when the database healthcheck is green.
- Configuration comes from environment variables, so the same image runs everywhere.
- The data is in a volume, so it stays when a container is recreated.

## Endpoints

The test accounts are `alice@test.org` and `bob@test.org`.
The password is `secret123` for both.

| Endpoint | Who | Example |
|---|---|---|
| `POST /auth/register` | everyone | `curl -X POST localhost:8080/auth/register -H "Content-Type: application/json" -d '{"email":"alice@test.org","username":"alice","password":"secret123"}'` → 201 |
| `GET /auth/me` | logged in | `curl -u alice@test.org:secret123 localhost:8080/auth/me` → 200 |
| `POST /listings` | seller | `curl -u alice@test.org:secret123 -X POST localhost:8080/listings -H "Content-Type: application/json" -d '{"title":"Bike","price":350,"category":"SPORTS"}'` → 201 + Location |
| `GET /listings/{id}` | everyone | `curl localhost:8080/listings/1` → 200 (404 if unknown or hidden) |
| `PUT /listings/{id}` | owner | `curl -u alice@test.org:secret123 -X PUT localhost:8080/listings/1 -H "Content-Type: application/json" -d '{"title":"Bike","price":300,"category":"SPORTS","active":false}'` → 200 |
| `DELETE /listings/{id}` | owner | `curl -u alice@test.org:secret123 -X DELETE localhost:8080/listings/1` → 204 |
| `GET /listings` | everyone | `curl "localhost:8080/listings?category=SPORTS&maxPrice=400&page=0&size=2"` → a page |

## Technical choices

- **Separate DTOs:** a client cannot set `id` or `owner`, and V1 and V2 can show different fields.
- **Rules in the service:** the controller only handles HTTP.
- **404 for a hidden listing:** other users cannot know it exists.
- **Additive migrations:** we never change a Liquibase file that is already applied.
- **HTTP Basic without session:** there is no cookie.
- **`BigDecimal` price with 2 decimals:** money stays exact.
- **Category saved by name:** reordering the enum does not break old rows.
- **Haversine in Java:** simple, but it loads all located listings in memory.

## TP2 — AI layer (MCP server)

### What we built

Our API is now also an MCP server (Model Context Protocol, version 2026-07-28).
An AI client can call our Java code with a question in natural language.

### What MCP is

A REST API is made for a developer who reads the documentation and writes the calls.
MCP is made for an AI client that discovers by itself what a server can do.
It is a standard, so one client can use many servers without special code for each one.

- Messages use JSON-RPC over HTTP, all on one route: `POST /mcp`.
- The client first asks for the list of tools (`tools/list`). Each tool has a name,
  a description and a schema of its parameters. Spring AI builds them from our annotations,
  so the descriptions matter: the AI reads them to choose.
- Then the client calls one (`tools/call`) and reads the result.

```mermaid
sequenceDiagram
    participant U as User
    participant A as AI client
    participant M as Our API (/mcp)
    participant S as ListingService
    U->>A: "Change the price of listing 55 to 300"
    A->>M: tools/call change_listing_price (Basic auth)
    M->>S: same service as the REST API
    S-->>M: owner check, then update
    M-->>A: result, or an error starting with 403 / 404
    A-->>U: answer in natural language
```

MCP is a second door to the same middleware. It does not add a second set of rules.

### Our tools

The MCP endpoint is on the same port 8080. It uses Spring AI 2.1 with `protocol: MODERN`.
We expose three tools in `com.app.listings.ai.tools.ListingTools`:

| Tool | Parameters | What it does |
|---|---|---|
| `get_listing` | `id` (required) | reads one listing, same data as `GET /listings/{id}` |
| `list_listings` | `category`, `maxPrice` (optional) | searches the listings, same rules as `GET /listings` (first 100, by id) |
| `change_listing_price` | `id`, `newPrice` | changes the price of one of the caller's own listings |

- The tools call our TP1 `ListingService`. They never touch the database directly.
  So the rules of TP1 stay the same (hidden listings, owner check).
- `AiToolsConfig` publishes the tools with a `ToolCallbackProvider`.
- `AiErrorMapper` turns the TP1 exceptions into tool errors that start with the status:
  `404` for an unknown listing and `403` for a listing of someone else.
- `change_listing_price` checks the new price first. A price of 0 or less gives a tool error `422 newPrice`
  and the service is not called.

### The other direction: our API calls an AI (bonus 5)

`POST /listings/{id}/ai-description` (owner only) asks Gemini for a short description
built from the listing fields. Here Gemini is an external service, so we treat it like Nominatim:
there is a timeout (10 seconds) and one attempt only.

But the answer to a failure is different. A listing can be saved without coordinates,
while a description cannot exist without the model. So the API answers `503` with
`code: LLM_UNAVAILABLE`, which tells the client that our API works and that it can try later.
It is also the answer when there is no key.

We could not get a real description from Gemini: Google refused our key with `403 PERMISSION_DENIED`
(free tier not available for our project). So we only checked the failure cases.

### How to run

```bash
docker compose up -d --build
```

The MCP tests are in the Bruno collection of the TP2 repository (`middleware-ia-tp/bruno`).
The setup folder must run in the same command as the step folder,
because it keeps the id of the listing it creates:

```bash
npx @usebruno/cli run "Setup - accounts and listing" "Step 1 - MCP server" --env local
npx @usebruno/cli run "Setup - accounts and listing" "Step 2 - Read tools" --env local
npx @usebruno/cli run "Setup - accounts and listing" "Step 4 - Write tool and ownership" --env local
```

Results (each run includes the setup folder):

| Run | Requests passed | Tests passed |
|---|---|---|
| Step 1 | 6/6 | 9/9 |
| Step 2 | 8/8 | 15/15 |
| Step 4 | 10/10 | 17/17 |

For the bonus the Gemini key is read from the environment only:

```bash
export GEMINI_API_KEY="..." 
docker compose up -d --build
```

### The AI client

We used Antigravity (Google). Its file `mcp_config.json` has this entry:

```json
{
  "mcpServers": {
    "listings": {
      "serverUrl": "http://localhost:8080/mcp",
      "headers": { "Authorization": "Basic YWxpY2VAdGVzdC5vcmc6c2VjcmV0MTIz" }
    }
  }
}
```

The header is `alice@test.org:secret123` in base64. So the AI acts as the seller alice.
These are the test accounts of the TP, not real passwords.

### Transcript

**1. The client sees our three tools**

![tools](docs/tp2/01-ia-outils.png)

**2. Read: "What do you have in sports under 500?"**

The client chose `list_listings` by itself and filled the parameters:

![tool call](docs/tp2/02-ia-lecture-appel.png)

Its answer:

![answer](docs/tp2/03-ia-lecture-reponse.png)

The same listing read with the REST API. Listing 55 is a Bike at 320.00 in both:

![curl 55](docs/tp2/04-curl-55-avant.png)

**3. Write on her own listing: "Change the price of listing 55 to 300"**

![write](docs/tp2/05-ia-ecriture.png)

The REST API shows the new price. It was 320.00 and it is now 300.00:

![curl 55 after](docs/tp2/06-curl-55-apres.png)

**4. Write on a listing of bob: refused with 403**

We created listing 57 with the account of bob:

![bob listing](docs/tp2/07-curl-bob-cree-57.png)

Then we asked the client (logged as alice) to change its price to 10.
Our code refused:

![403](docs/tp2/08-ia-403.png)

The price did not change. It is still 80.00:

![curl 57](docs/tp2/09-curl-57-inchange.png)

### Decision log

- **Why Basic auth on `/mcp`.** The MCP route keeps the default deny of TP1.
  Without the header the client gets 401 and cannot even list the tools.
  With the header every tool call runs as one real seller. This is what makes the owner check work in the write tool.
- **Why the tools call the service.** The owner check and the visibility rules are in `ListingService`.
  If a tool used the repository it could skip them. Calling the service keeps one place for the rules.
- **Why the errors start with the status.** Spring AI already turns an exception into a tool result with `isError: true`.
  But the raw message does not say if the listing is missing or forbidden.
  With `404 …` or `403 …` at the start the AI can explain the real reason to the user.
- **The AI chooses, our code decides.** The client picks the tool and the parameters.
  It cannot go around the rules: in the transcript it tried to change a listing of bob and got 403.
- **Spring AI is not the Gemini call.** Spring AI makes our API an MCP server: an AI calls us.
  In the bonus it is the opposite: our API calls Gemini with the `google-genai` SDK.
  They are two different libraries for two different directions.
- **Why the Gemini key is in the environment only.** A key in the code or in `application.yml` would end in git history and anyone could use it.
  `docker-compose.yml` only has `GEMINI_API_KEY: ${GEMINI_API_KEY:-}`, a reference and not the value.
  Without a key the endpoint answers 503 and not 500.
