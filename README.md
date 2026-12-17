# Spring Boot TP1 — listings API

Zahra Keciri and Celia (pair work)

## What we built

This project is a classifieds API. Sellers can post listings and anyone can read them.
It uses Spring Boot 4 with PostgreSQL and Liquibase.

The subject of the module is middleware: the software layer between the clients and the data.
It receives requests, checks who is calling, applies the business rules, talks to other systems
and answers in an agreed format. This README explains how our project does each of these jobs.

We did all the core steps: 1, 2a to 2e, 3, 5, 6a, 6b and 8.
We also did the bonus steps 4 (XML), 7 (geolocation) and 9 (distance search).

TP2 (AI subject) is on the branch `tp2-ia`.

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

The benefit is that a rule is written in one place. TP2 (branch `tp2-ia`) shows it: it adds a second way
to call the API (an AI client) that reuses the same service, so it obeys the same rules.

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
