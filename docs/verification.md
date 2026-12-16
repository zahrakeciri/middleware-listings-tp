# TP1 (Spring Boot) — verification

Every `Verify` box of [`../exercise.md`](../exercise.md) names a folder of the
**Bruno** collection (`bruno/`) to run, and sometimes a table to read in
**Adminer**. Both tools are set up in [`../README.md`](../README.md),
"Verification tools". This file holds only what Bruno cannot do: restarting
the application, preparing a slow geocoder, and the final build. Each section
number below is the one the exercise links to.

> **Prerequisite:** the stack runs (see [`../README.md`](../README.md), "Run").
> The commands below use `bash` and Docker Compose, from the folder of this
> project.

## 1) Bruno in a terminal (optional)

The Bruno app is enough. To run a folder from a terminal instead (needs
Node.js):

```bash
cd bruno
npx @usebruno/cli run "Step 2a - Create" --env local   # one folder
npx @usebruno/cli run -r --env local                   # the whole collection
```

## 2) Step 5 — restart on existing data

An additive migration must run on the data already in the database, then
leave it untouched:

```bash
docker compose up -d --build listings-api       # no "down -v": the data stays
```

Then, in Bruno, run again the folders `Step 2a - Create` to `Step 3 - Access
rules`: every test is still green. In Adminer, table `listing`, *Select data*:
the rows created before the migration have `NULL` in the 7 new columns.

## 3) Step 7 (bonus) — a geocoder that never answers

The folder `Step 7 - Geolocation timeout (bonus, needs slow-geo)` needs a server that accepts the
connection and never answers, so that the **read timeout** ends the call (a
non-routable address often fails at once and proves nothing about timeouts).

```bash
docker run -d --rm --name slow-geo --network middleware alpine:3.16.3 \
  sh -c 'nc -lk -p 80 -e sleep 3600'
```

In `docker-compose.yml`, add to `listings-api.environment` the line
`LISTINGS_GEO_ENDPOINT: "http://slow-geo"`, then
`docker compose up -d listings-api` (no rebuild needed). Run the folder, then
read your WARN line:

```bash
docker compose logs --since 2m listings-api | grep WARN | tail -1
# expected: the address and "Read timed out"
```

Afterwards: remove the `LISTINGS_GEO_ENDPOINT` line,
`docker compose up -d listings-api`, and `docker rm -f slow-geo`.

## 4) Step 8 — the counter after a restart

```bash
docker compose restart listings-api
```

Then, in Bruno, open the request `Step 8 - Metrics` → `Counter exists` and
send it alone: status code 200 and `"value": 0.0`, before any creation.

## 5) Step 10 — from scratch

```bash
docker compose down -v && docker compose up -d --build   # fresh database
mvn clean verify                     # or the container command in README "Build & test"
grep -rnE "TODO|Not implemented|UnsupportedOperationException" src/main/java || echo "ok: no stub"
docker compose logs listings-api | grep -E " ERROR " || echo "ok: no ERROR"
```

Then, in Bruno: `Setup - accounts`, then every folder of the core steps and
of the bonus steps you did.

## 6) Stop

```bash
docker compose down          # keep the data
docker compose down -v       # wipe the database volume
```

## 7) Common issues

| Symptom | Cause | Fix |
|---|---|---|
| Every Bruno request answers 401 | the accounts do not exist | run the folder `Setup - accounts` |
| Bruno complains about `{{baseUrl}}` | no environment selected | select `local` (top right) |
| `500` with `Not implemented yet` | the endpoint is still a stub | implement it (the step that owns it) |
| `500` where a `4xx` is expected | an exception of your code (or `AccessDeniedException`) reached the catch-all `@ExceptionHandler(Exception.class)` | add its handler (exercise, Appendix C); Spring MVC exceptions are already mapped by the base class |
| `401` on the endpoint `GET /listings` | public reads not permitted yet | Step 3 |
| `403` on your own `PUT` request | owner check compares the wrong ids | compare `listing.owner.id` with the caller's `User.id`, not the email |
| Liquibase `checksum` error at boot | an applied changeSet was edited | revert it; put the change in a new changeSet |
| `?version=V2` returns V1 fields | the V2 mapping is missing or not versioned | Step 6b, `version = "2"` |
| `403` instead of `404` for bob on a hidden listing | the write path checks the owner before the visibility | load the listing with the read rule first (Step 3, item 5) |
| `?version=V99` is 400 without `availableVersions` | the inherited handler answers, yours is missing | Step 6a, item 3 |
| `/actuator/metrics/listings.creations` is 404 | counter created lazily | register it in the constructor (Step 8) |
| XML request answered with 415 | XML dependency missing, or Jackson 2 groupId | Step 4, `tools.jackson.dataformat` |
| Java change not visible | image not rebuilt | `docker compose up -d --build listings-api` |
