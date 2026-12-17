# Spring Boot TP1 + TP2 (AI) — listings API

Zahra Keciri and Celia (pair work)

## What we built

This project is a classifieds API. Sellers can post listings and anyone can read them.
It uses Spring Boot 4 with PostgreSQL and Liquibase.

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

Every error is a problem detail (RFC 9457). The main codes are:

- 400 when the body or a parameter is wrong
- 401 when there is no login or a wrong password
- 403 when the user is not the owner
- 404 when the listing does not exist or is hidden
- 409 when the email is already used
- 422 when a field is not valid (the answer has a `fields` map)

## Versioning

- The version is chosen with `?version=V1` or `?version=V2`. Without it the API uses V1.
- An unknown version like `?version=V99` gives 400 with the list `availableVersions`.
- V1 answers have the headers `Deprecation` and `Sunset` because V1 will stop one day.
- V2 adds `negotiable` for everyone.
- In V2 the owner also sees `active` and the address and the coordinates.
- A V1 `PUT` never changes the V2 fields.
- The documentation is at `/v3/api-docs/listings-v1` and `/v3/api-docs/listings-v2`.
  Swagger UI is at `/swagger-ui.html`.

Example: `curl -u alice@test.org:secret123 "localhost:8080/listings/1?version=V2"`

## Metrics

`GET /actuator/metrics/listings.creations` counts the listings created in V1 and V2.
It starts at 0. It only goes up when a creation works (201).

## XML (bonus)

The listing endpoints read and write JSON or XML. JSON is the default. Errors are always JSON.

```bash
curl -u alice@test.org:secret123 -X POST localhost:8080/listings -H "Content-Type: application/xml" -H "Accept: application/xml" -d '<listing><title>Kayak</title><price>500</price><category>SPORTS</category></listing>'
```

## Geolocation (bonus)

A V2 `POST` or `PUT` with a `streetAddress` asks Nominatim for the coordinates.
The timeout is 3 seconds. If Nominatim fails, the listing is saved without coordinates and a WARN is logged.

## Distance search (bonus)

`curl "localhost:8080/listings?version=V2&lat=48.86&lng=2.35&radius=5"` (radius in km, closest first).

We compute the distance in Java with the Haversine formula. It is simple and precise enough,
but every listing with coordinates is loaded in memory. With many listings we would filter in SQL first
(bounding box or PostGIS).

## Database

Liquibase creates the columns at startup. We added two files:

- `v1.0.2-listing.yaml` adds the V1 columns of `listing` (title, price, category...).
- `v1.1-v2-fields.yaml` adds the V2 columns (negotiable, address, coordinates). They can be empty so the old rows stay valid.

## Technical choices

- We use DTOs separate from the entity. This way a client cannot set `id` or `owner` or `creationDate`.
  It also lets V1 and V2 show different fields.
- The rules are in the service. The controller only handles HTTP.
- A hidden listing gives 404 and not 403 to other users. This way they cannot know it exists.
- The Liquibase migrations only add columns. We never change a file that is already applied.
- Login uses HTTP Basic with no session. There is no cookie.
- The price is a `BigDecimal` with 2 decimals so it stays exact.
- The category is saved by its name and not by its position.

## TP2 — AI layer (MCP server)

### What we built

Our API is now also an MCP server (Model Context Protocol, version 2026-07-28).
An AI client can call our Java code with a question in natural language.

- The MCP endpoint is `POST /mcp` on the same port 8080. It uses Spring AI 2.1 with `protocol: MODERN`.
- We expose three tools in `com.app.listings.ai.tools.ListingTools`:

| Tool | Parameters | What it does |
|---|---|---|
| `get_listing` | `id` (required) | reads one listing, same data as `GET /listings/{id}` |
| `list_listings` | `category`, `maxPrice` (optional) | searches the listings, same ids as `GET /listings` |
| `change_listing_price` | `id`, `newPrice` | changes the price of one of the caller's own listings |

- The tools call our TP1 `ListingService`. They never touch the database directly.
  So the rules of TP1 stay the same (hidden listings, owner check).
- `AiToolsConfig` publishes the tools with a `ToolCallbackProvider`.
- `AiErrorMapper` turns the TP1 exceptions into tool errors that start with the status:
  `404` for an unknown listing and `403` for a listing of someone else.
- `change_listing_price` checks the new price first. A price of 0 or less gives a tool error `422 newPrice`
  and the service is not called.
- Bonus 5: `POST /listings/{id}/ai-description` (owner only) asks Gemini for a short description
  built from the listing fields. Without a key the answer is `503` with `code: LLM_UNAVAILABLE`.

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

Results: Step 1 6/6, Step 2 15/15, Step 4 17/17.

For the bonus the Gemini key is read from the environment only:

```bash
export GEMINI_API_KEY="..."      # never written in the repo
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
  Without a key the endpoint answers 503 and not 500.cd ~/middleware-listings-tp-main/middleware-listings-tp-main