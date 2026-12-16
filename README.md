# Spring Boot TP1 — listings API

Zahra Keciri and Celia (pair work)

## What we built

This project is a classifieds API. Sellers can post listings and anyone can read them.
It uses Spring Boot 4 with PostgreSQL and Liquibase.

We did all the core steps: 1, 2a to 2e, 3, 5, 6a, 6b and 8.
We also did the bonus steps 4 (XML), 7 (geolocation) and 9 (distance search).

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