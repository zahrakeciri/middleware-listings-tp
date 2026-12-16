# Classifieds API — Progressive Implementation (TP1)

## Overview

You are building a **classifieds listings** micro-service, in pairs. The
skeleton you receive compiles, boots, and passes a context test
(`ListingsSmokeTest`). Your job is to implement the API **feature by
feature**, in the order below. The **core** steps fit in about **5h30**; the
**bonus** steps fill the rest of the session.

The specification describes **behaviors, contracts, and status codes**. It does
**not** prescribe the internal design: structure the code as you see fit, as
long as the **observable behavior** matches the contract.

**Validation method (the contract):** each step's **`Expected behavior`** is
the contract. Its **`Verify`** section (Step 10: **`Final checks`**) is the
definition of done:
- one folder of the **Bruno** collection to run: every test green. Each
  test is named after a rule of *Expected behavior*, which stays the
  reference;
- when needed, a table to read in **Adminer**, a `grep` in the code, or a
  restart described in [`docs/verification.md`](docs/verification.md).

Both tools are set up in [`README.md`, "Verification tools"](README.md).

Writing Java tests is **encouraged but optional**; it is **not** part of the
deliverable. `ListingsSmokeTest` is the minimum that must stay green
(`mvn clean verify`).

New to Maven or Spring Boot, or writing tests? Read
[`docs/primer.md`](docs/primer.md) first (5 minutes).

> **Prerequisite:** none — this is TP1. Install and run instructions are in
> [`README.md`](README.md).

### How to read a step

| Section | What it gives you |
|---|---|
| **Outcome** | the observable result, in one or two lines |
| **Why this step** | the concept taught and the real problem it solves |
| **How it fits** | where the request goes and which part you change (when several layers are involved) |
| **Build it** | the changes, grouped by layer, in order; the `→` line under each item says what breaks without it |
| **Checkpoint** | a quick call to confirm a group works before starting the next one |
| **Expected behavior** | the contract: statuses, bodies, rules |
| **Verify** | the definition of done: the Bruno folder to run, plus the checks the table cannot show (Adminer, `grep`, restart) |
| **If you are stuck** | folded: open it only when blocked; pointers to the class, annotation, or documentation, never the full code |

---

## Domain & data model (this TP)

Everything you build sits on this domain. Each step below is one facet of it.

### Actors

| Actor | What they can do |
|---|---|
| **Visitor** (anonymous) | Browse and read any *active* listing. No account. |
| **Seller** (the only role) | A registered user who creates and manages **their own** listings. Every registered account is a `SELLER`. There is no admin role. |

### Entities

**`User`** — a seller account (table `app_user`, **provided**).

| attribute | note |
|---|---|
| `id` | primary key (surrogate) |
| `email` | **unique**, the Basic-auth login |
| `username` | displayed name |
| `passwordHash` | BCrypt hash; the raw password is never stored |
| `role` | always `SELLER` |
| `registrationDate` | account creation time (ISO-8601) |

**`Listing`** — an item offered for sale (table `listing`, **you complete it**).

| attribute | V1 (Step 2a) | V2 (Steps 5-6b) | visible to |
|---|:--:|:--:|---|
| `id`, `title` (1-120), `description` (0-2000), `price` (>0), `category` (9 values), `creationDate` | ✓ | ✓ | everyone |
| `active` | stored | ✓ | owner only (V2) |
| `negotiable` | — | ✓ | everyone (V2) |
| `streetAddress`, `city`, `postalCode`, `country`, `latitude`, `longitude` | — | ✓ | owner only (V2) |

### Relationship

```mermaid
erDiagram
    User ||--o{ Listing : "owns (listing.user_id)"
```

The relation is the `owner` attribute of `Listing` (`@ManyToOne`).

### Lifecycle

```mermaid
stateDiagram-v2
    direction LR
    [*] --> Active : POST
    Active --> Hidden : owner sets active = false
    Hidden --> Active : owner sets active = true
    Active --> [*] : owner DELETE
    Hidden --> [*] : owner DELETE
    note right of Active : listed and readable by everyone
    note right of Hidden : owner only, 404 for everyone else
```

> Keep these four ideas in mind (*actors, the two entities, the 1-to-N
> ownership, the active lifecycle*): almost every `Expected behavior` below is
> a rule about one of them.

### The layers of this project

Every request crosses the same layers. Each step changes one or more of them.

```mermaid
flowchart TD
    req(["HTTP request"])
    sec["<b>security chain</b><br/>config/SecurityConfig<br/><i>who may call? (401)</i>"]
    ctl["<b>controller</b><br/>web/controller/* · web/dto/*<br/><i>HTTP in/out: parameters, DTOs, status codes<br/>the JSON contract (what the client sends and sees)</i>"]
    svc["<b>service</b><br/>application/service/*<br/><i>business rules: ownership, visibility, defaults</i>"]
    repo["<b>repository</b><br/>domain/repository/* · domain/entity/*<br/><i>queries · Java view of the tables (JPA)</i>"]
    db[("<b>database</b><br/>db/changelog/*.yaml<br/><i>the tables themselves (Liquibase)</i>")]
    adv["<b>web/advice/GlobalExceptionHandler</b><br/><i>errors from any layer → problem detail + status</i>"]
    req --> sec --> ctl --> svc --> repo --> db
    sec & ctl & svc & repo -.-> adv
```

In the *How it fits* diagrams of the steps, the highlighted boxes are the
parts you write in that step; the others are provided or already built.

---

## Scope

| Track | Steps | Indicative time |
|---|---|---|
| **CORE** (required) | 1 · 2a-2e · 3 · 5 · 6a · 6b · 8 | ~5h30 |
| **BONUS** (start only when the core `Verify` lists are green) | 4 (JSON + XML) · 7 (GPS enrichment) · 9 (distance search) | ~2h30 |
| **DELIVERY** | 10 (final integration) | ~0h30 |

```mermaid
flowchart TD
    subgraph core1["CORE, in order"]
        direction LR
        s1["1<br/>accounts"] --> s2["2a-2e<br/>create, read, update,<br/>delete, search"] --> s3["3<br/>access rules"]
    end
    subgraph core2[" "]
        direction LR
        s5["5<br/>V2 columns"] --> s6a["6a<br/>routing"] --> s6b["6b<br/>V2 contract"] --> s8["8<br/>metrics"]
    end
    subgraph bonus["BONUS"]
        direction LR
        s4["4<br/>JSON + XML"]
        s7["7<br/>GPS"]
        s9["9<br/>distance"]
        s4 ~~~ s7 ~~~ s9
    end
    core1 --> core2 --> s10["10<br/>delivery"]
    core2 -. "core green" .-> bonus -.-> s10
    classDef bonusStep stroke-dasharray:4 3
    class s4,s7,s9 bonusStep
```

Bonus steps keep their number (Step 4 sits between 3 and 5); skip them on
the first pass.

---

## Conventions

- **Vocabulary** used in every step:
  - an **endpoint** is an HTTP method plus a path, e.g. the endpoint
    `GET /listings/{id}`;
  - the method says what the request does: `GET` reads, `POST` creates,
    `PUT` replaces, `DELETE` deletes;
  - every response carries an **HTTP status code**: `2xx` for a success,
    `4xx` for an error of the client's request, `5xx` for an error of the
    server. In the tables, the *Status* and *Errors* columns list these
    codes.
- Timestamps are ISO-8601 (`2026-11-10T09:30:00Z`).
- Monetary amounts are decimals with 2 digits (`350.00`).
- Error responses are **problem details** (RFC 9457), with the content type
  `application/problem+json` whatever the `Accept` header:
  - shape: `{ "title": "Not Found", "status": 404, "detail": "Listing 42 not found", "instance": "/listings/42" }`;
  - extra members: `fields` (422, one entry per invalid field) and
    `availableVersions` (unknown version, Step 6a);
  - every status and the exception behind it: [Appendix C](#appendix-c--status-codes).
- **Errors of your code:** an exception you throw needs a handler in
  `GlobalExceptionHandler`, otherwise it returns **500**. Step 2b explains
  the mechanism; each step names the handler to add.
- Content type: `application/json` by default; `application/xml` is added in
  Step 4 (bonus).
- API versions: `V1` and `V2`, selected with the query parameter
  `?version=V1|V2` (Step 6a). No parameter means V1.
- Authentication: **HTTP Basic**, no login form, no session.
- Test accounts used in every `Verify`: `alice@test.org` (owner) and
  `bob@test.org` (non-owner), password `secret123`.
- **Rebuild after every Java change:** in Docker mode the container runs the
  image built earlier, so a change is not in it until
  `docker compose up -d --build listings-api` (see [`README.md`](README.md)).

---

## Step 1 - User accounts   CORE

**Outcome** — A visitor registers with the endpoint `POST /auth/register`,
which answers the HTTP status code **201** (*Created*); they then read their
own account with the endpoint `GET /auth/me` over HTTP Basic, which answers
the status code **200** (*OK*).

**Why this step** — You learn how a controller **delegates**: it translates
HTTP into a service call and the result back into HTTP, and holds no business
logic. Accounts are also the prerequisite of everything else: a listing needs
an owner.

### How it fits

```mermaid
flowchart LR
    reg(["POST /auth/register"]) --> ac
    me(["GET /auth/me"]) --> sc["security chain<br/><i>checks Basic, provided</i>"] --> ac
    ac["<b>AuthController</b><br/><i>the only part you write in this step</i>"]
    ac -- "register" --> us["UserService"]
    ac -- "findByEmail" --> us
    us --> ur["UserRepository"] --> t[("app_user")]
    classDef todo fill:#fde68a,stroke:#b45309,stroke-width:2px,color:#111
    class ac todo
```

### Build it

Everything except the controller is **provided**: entity, repository, service,
DTOs, BCrypt encoder, the interface `UserDetailsService`, and the handlers of
the status codes 409 and 422. Do not re-implement them.

1. **Inject** the interface `UserService` into
   `web/controller/AuthController.java`.
   → The controller does not create accounts itself: the provided service
   checks uniqueness (status code 409 when the email is taken), hashes the
   password, and sets the role.
2. **Wire** the method `register`:
   - take a request body of the class `UserRequestDto`, annotated with
     `@Valid`;
   - call the method `UserService.register`;
   - return `UserResponseDto.from(user)` (the factory method `from`) with **201**.

   → Without the annotation `@Valid`, invalid input reaches the database
   instead of returning the status code 422. Returning the entity `User`
   instead of the DTO would put the password hash in the JSON.
3. **Wire** the method `me`:
   - get the authenticated email from Spring Security;
   - load the user with the method `UserService.findByEmail`;
   - return `UserResponseDto.from(user)`.

   → With HTTP Basic there is no session or token: Spring Security has
   already checked the credentials of this request; `me` only reads whose
   they are.

### Expected behavior

| Request | Status | Body |
|---|---|---|
| `POST /auth/register`, valid payload | **201** | `id`, `email`, `username`, `role: "SELLER"`, `registrationDate`; **no** `password`, **no** `passwordHash` |
| `POST /auth/register`, email already used | **409** | problem detail |
| `POST /auth/register`, invalid email / blank username / password < 6 chars | **422** | problem detail with a `fields` map |
| `GET /auth/me`, no credentials or wrong password | **401** | — |
| `GET /auth/me`, valid Basic credentials | **200** | same shape as the register response |

- The password is stored as a BCrypt hash in `app_user.password_hash`, never in
  plain text.
- Every account receives the role `SELLER`.

### Verify

- [ ] Bruno, folder `Step 1 - Accounts`: every test is green
- [ ] Adminer, table `app_user`, *Select data*: the `password_hash` of `alice@test.org` starts with `$2a$`, never `secret123`

<details>
<summary><strong>If you are stuck</strong></summary>

- `ResponseEntity.status(...)` or the annotation `@ResponseStatus` sets 201.
- The current user: a controller parameter of type `Authentication` (or
  `Principal`);
  its method `getName()` returns the email.
- There is **no** `/login` endpoint: HTTP Basic sends the credentials on every
  request. Reference:
  <https://docs.spring.io/spring-security/reference/7.1/servlet/authentication/passwords/basic.html>

</details>

---

## Step 2a - Create a listing   CORE

**Outcome** — An authenticated seller creates a listing with the endpoint
`POST /listings`, which answers the HTTP status code **201** (*Created*) and a
`Location` header; invalid input answers the status code **422**
(*Unprocessable Content*), a malformed body the status code **400**
(*Bad Request*).

**Why this step** — The first endpoint of a resource crosses every layer,
from the table to the JSON: you build each layer once, here, and Steps 2b-2e
add to layers that already exist. The request DTO is also the API's first filter:
it decides what a client may send and rejects invalid input before your code
runs.

> In Steps 2a-2e **every** call is authenticated (the skeleton requires it).
> Public reads, the owner-only rule, and hidden listings come in Step 3.

### How it fits

```mermaid
flowchart LR
    req(["POST /listings"]) --> ctl["<b>ListingController</b><br/>group C"] --> svc["<b>ListingService</b><br/>group C"] --> repo["ListingRepository<br/><i>provided</i>"] --> tbl[("<b>listing table</b><br/>group A")]
    din["<b>ListingRequestDto</b><br/>group B"] -. "request body" .-> ctl
    ctl -. "response body" .-> dout["<b>ListingResponseDto</b><br/>group B"]
    repo --- ent["<b>Listing entity</b><br/>group A"]
    din -. "invalid: 422<br/>malformed: 400" .-> adv["GlobalExceptionHandler<br/><i>provided</i>"]
    classDef todo fill:#fde68a,stroke:#b45309,stroke-width:2px,color:#111
    class ctl,svc,tbl,din,dout,ent todo
```

### Build it

**A. Storage — the table and its Java view**

1. **Create** `src/main/resources/db/changelog/v1.0.2-listing.yaml`: one or
   more `addColumn` changeSets on `listing`, with these columns:
   - `title` (VARCHAR 120, not null)
   - `description` (VARCHAR 2000)
   - `price` (NUMERIC 10,2, not null)
   - `category` (VARCHAR 32, not null)
   - `creation_date` (TIMESTAMP, not null)
   - `active` (BOOLEAN, not null, default `true`)
   - `user_id` (BIGINT, not null)

   → `ddl-auto: none`: Hibernate never creates columns. Without this file the
   table has only `id` and the first insert fails.
2. **Add** the `include` of `v1.0.2-listing.yaml` to `db.changelog-master.yaml`,
   after `v1.0.1-identity.yaml`.
   → Liquibase runs only the files listed in the master, in that order; a
   file that is not included is silently ignored.
3. **Complete** `domain/entity/Listing.java`:
   - add the class fields matching the V1 columns;
   - add `category` as an enum stored by name;
   - map `owner` with the annotation `@ManyToOne` to the entity `User`, on
     `user_id`;
   - add fluent `with*` setters, as in `User`.

   → The entity is how Java reads and writes the table. `owner` is what
   Step 3 compares with the caller. An enum stored by position would change
   meaning if someone reorders the enum `Category`.

> **Checkpoint** — rebuild; the app starts, and Adminer, table `listing`,
> *Show structure*, lists the 7 new columns.

**B. Contract — what the client sends and sees**

4. **Complete** `web/dto/ListingRequestDto.java`:
   - the fields `title`, `description`, `price`, `category`, and an optional
     `active`;
   - one Jakarta validation annotation per rule of the 422 list in
     *Expected behavior*.

   → The annotations produce 422 before your code runs. A DTO separate
   from the entity prevents a client from setting `id`, `owner`, or
   `creationDate`.
5. **Complete** `web/dto/ListingResponseDto.java`:
   - the V1 fields `id`, `title`, `description`, `price`, `category`,
     `creationDate`;
   - a static factory method that builds the DTO from a `Listing` entity.

   → Step 6b makes V1 and V2 responses differ; that is only possible if the
   JSON comes from a DTO, not from the entity.

**C. Endpoint — the rule and the HTTP call**

6. **Implement** the method `create` in the interface `ListingService` and
   the class `ListingServiceImpl`:
   - replace the `Object dto` parameter with your request DTO;
   - set the owner, `creationDate` (truncated to microseconds), and
     `active = true`;
   - save the listing and return it.

   → Rules live in the service so that every endpoint, and V2 later, reuses
   them. A PostgreSQL `TIMESTAMP` keeps microseconds: an untruncated
   `Instant.now()` (nanoseconds on Linux) makes the response body of the
   `POST` request differ from the one of the `GET` request of Step 2b.
7. **Implement** the endpoint `POST /listings` in
   `web/controller/ListingController.java`:
   - a request body annotated with `@Valid`;
   - the caller's id, resolved with the method `UserService.findByEmail`;
   - **201**, a `Location` header, and the created listing
     as body.

   → The controller only translates HTTP. Without the annotation `@Valid` the
   annotations of item 4 are never checked. `Location` is the URL of the new
   resource: the client reads it there instead of building it.

### Expected behavior

| Method | Path | Success | Errors |
|---|---|---|---|
| POST | `/listings` | **201** + body + `Location` (URL of `/listings/{id}`) | 422, 400, 401 |

- The V1 body contains exactly `id`, `title`, `description`, `price`,
  `category`, `creationDate` (`description` is omitted when null).
- Each error status code has one cause; all three are provided. Your DTO
  decides when the 422 and the 400 happen:

| Status | Cause | Raised by |
|---|---|---|
| **422** + `fields` | an invalid field (list below) | Jakarta validation, through `@Valid` |
| **400** | a malformed JSON body, or an unknown `category` value (`"NONSENSE"`): a parse error, not a validation error | Jackson, while reading the body |
| **401** | no or wrong credentials | the security chain |

- The rules that answer 422:
  - a blank title, or a title > 120 chars;
  - a description > 2000 chars;
  - `price ≤ 0`;
  - a missing `price` or `category`.
- Every error body is a problem detail (*Conventions*).

### Verify

- [ ] Bruno, folder `Step 2a - Create`: every test is green (the migration included)
- [ ] Adminer, table `listing`, *Show structure*: the 7 V1 columns with the types of item 1

<details>
<summary><strong>If you are stuck</strong></summary>

**Bruno**

- Every request answers 401: run the folder `Setup - accounts` first (once
  per fresh database).
- An error about `{{baseUrl}}` or an invalid URL on every request: select the
  environment `local` (top right).

**A. Storage**

- Liquibase `addColumn`:
  <https://docs.liquibase.com/change-types/add-column.html>. Never edit
  `v1.0-init.yaml` or `v1.0.1-identity.yaml`: they are already applied, and
  Liquibase refuses to start when an applied changeSet changes.
- The master already contains the `include` of item 2, commented out:
  uncomment it.
- The annotation `@Enumerated(EnumType.STRING)` stores `SPORTS`, not `5`.
- `owner`: `@ManyToOne(fetch = FetchType.LAZY, optional = false)` with the
  annotation `@JoinColumn(name = "user_id")`. A snake_case column needs the
  annotation `@Column(name = "creation_date")`. `User.java` is a complete
  example of the other annotations.
- `price` is of type `BigDecimal`: a `double` cannot hold `350.00` exactly.

**B. Contract**

- Jakarta validation annotations: `@NotBlank`, `@Size(max = …)`, `@NotNull`,
  `@Positive`. The class `UserRequestDto` already uses the annotations
  `@NotBlank` and `@Size`. Reference:
  <https://jakarta.ee/specifications/bean-validation/3.1/apidocs/jakarta/validation/constraints/package-summary>
- The response factory method follows `UserResponseDto.from(User)`.

**C. Endpoint**

- `Instant.now().truncatedTo(ChronoUnit.MICROS)`.
- The owner: load `User` with the method `UserRepository.findById`, or
  the method `getReferenceById` to avoid a `SELECT`.
- The caller: a controller parameter of type `Authentication`; its method
  `getName()` returns the email.
- `ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}")` builds the
  `Location` (absolute URL, without the query string: `?version=` is not
  copied); `ResponseEntity.created(uri).body(dto)` answers **201** with it,
  and replaces the annotation `@ResponseStatus` of the skeleton.

</details>

---

## Step 2b - Read a listing   CORE

**Outcome** — The endpoint `GET /listings/{id}` answers the HTTP status code
**200** (*OK*) and the listing, with the same body as the `POST` request that
created it; an unknown id answers the status code **404** (*Not Found*).

**Why this step** — A missing resource is an error of the client's request (a
`4xx` status code), not a failure of the server (`5xx`). This step sets the
error pattern of the whole API:
- the service throws a **domain exception** that says *what* went wrong,
  with no HTTP in it;
- the class `GlobalExceptionHandler` decides *which status* it becomes, once
  for every endpoint.

Who writes which error in `GlobalExceptionHandler`:
- it extends Spring's class `ResponseEntityExceptionHandler`: the exceptions
  raised by Spring MVC itself (unreadable body, wrong parameter, unknown
  path, unsupported method or media type) are already mapped by this base
  class, nothing to write;
- the exceptions of **your** code need a handler of their own; without one
  they reach the catch-all `@ExceptionHandler(Exception.class)`, which
  answers 500.

Steps 2c, 2d and 3 reuse this exception with no new handler.

### How it fits

```mermaid
flowchart LR
    req(["GET /listings/{id}"]) --> ctl["<b>ListingController</b><br/>item 4"] --> svc["<b>ListingService</b><br/>item 3"] --> repo["ListingRepository<br/><i>provided</i>"]
    svc -. "unknown id:<br/>ResourceNotFoundException" .-> adv["<b>GlobalExceptionHandler</b><br/>item 2"] --> e404["404"]
    classDef todo fill:#fde68a,stroke:#b45309,stroke-width:2px,color:#111
    classDef err fill:#fecaca,stroke:#b91c1c,color:#111
    class ctl,svc,adv todo
    class e404 err
```

### Build it

1. **Create** `domain/exception/ResourceNotFoundException.java`.
   → The service says "no such listing" in domain terms, without knowing
   HTTP. Without it, the service can only return `null` and every caller has
   to check it.
2. **Add** to `web/advice/GlobalExceptionHandler.java` a handler that maps
   the exception `ResourceNotFoundException` to **404**.
   → An exception of your code has no status code: without this handler it
   reaches the catch-all, which answers the status code **500**
   (*Internal Server Error*).
3. **Implement** the method `findById` in the interface `ListingService` and
   the class `ListingServiceImpl`: an unknown id throws
   `ResourceNotFoundException`.
   → Step 3 adds the visibility rule here; the methods `update` and `delete`
   load the listing through this method, so they inherit both 404 and that
   rule.
4. **Implement** the endpoint `GET /listings/{id}` in the class
   `ListingController`.
   → The controller converts the entity with the factory of Step 2a: the
   response body of a `GET` request has the same shape as the one of a
   `POST` request.

### Expected behavior

| Method | Path | Success | Errors |
|---|---|---|---|
| GET | `/listings/{id}` | **200** | 404, 400, 401 |

- A `GET` request on the `Location` URL returned by the `POST` request of
  Step 2a answers the same body, `creationDate` included.
- Status code **404** for an unknown id: a problem detail whose `detail`
  names the id.
- Status code **400** for a non-numeric id (`/listings/abc`): provided by the
  base class.

### Verify

- [ ] Bruno, folder `Step 2b - Read`: every test is green (the `GET` request follows the `Location` header of the `POST` request)

<details>
<summary><strong>If you are stuck</strong></summary>

- A domain exception extends the class `RuntimeException`, like the provided
  exception `EmailAlreadyExistsException`; its message becomes the `detail`.
- The handler follows the provided 409 one: a method annotated with
  `@ExceptionHandler` that returns an object of the class `ProblemDetail` (the
  method `ProblemDetail.forStatusAndDetail`). Do not put the annotation
  `@ResponseStatus` on the exception: the domain would then depend on HTTP.
  Reference:
  <https://docs.spring.io/spring-framework/reference/7.0/web/webmvc/mvc-ann-rest-exceptions.html>
- `findById` of a Spring Data repository returns an object of
  type `Optional`:
  its method `orElseThrow(...)` throws your exception.
- The test *same body as the POST request* fails on `creationDate` only: the
  truncation of Step 2a, item 6, is missing.
- The request *Read through Location* fails with an invalid URL: the
  `Location` header of Step 2a, item 7, is absent or does not point to the
  listing.

</details>

---

## Step 2c - Update a listing   CORE

**Outcome** — The seller replaces a listing with the endpoint
`PUT /listings/{id}`, which answers the HTTP status code **200** (*OK*) and
the updated listing; input is validated as on creation; an unknown id
answers the status code **404** (*Not Found*).

**Why this step** — A `PUT` request sends the whole listing and the server
replaces the stored one: the same request sent twice gives the same result.
Reusing the request DTO gives one set of rules for creation and update;
reusing the method `findById` gives the 404 of Step 2b with no new code.

### Build it

1. **Implement** the method `update` in the interface `ListingService` and
   the class `ListingServiceImpl`:
   - return the updated entity `Listing` (the skeleton returns `void`);
   - replace the `Object dto` parameter with your request DTO;
   - load the listing with `findById`;
   - replace `title`, `description`, `price`, `category`; change `active`
     only when the request sends it.

   → The controller answers with the new body, so it needs the updated
   entity. Loading through `findById` gives 404, and in Step 3 the
   visibility rule.
2. **Implement** the endpoint `PUT /listings/{id}` in the class
   `ListingController`, with a request body annotated with `@Valid`.
   → Without the annotation `@Valid`, an update could store a blank title that
   creation rejects.

### Expected behavior

| Method | Path | Success | Errors |
|---|---|---|---|
| PUT | `/listings/{id}` | **200** + updated body | 404, 422, 400, 401 |

- A `PUT` request replaces `title`, `description`, `price`, `category`: a
  field absent from the request is cleared (`description`) or rejected
  (status code 422).
- `active` is optional: absent means unchanged.
- `id`, `creationDate`, and the owner never change.

### Verify

- [ ] Bruno, folder `Step 2c - Update`: every test is green

<details>
<summary><strong>If you are stuck</strong></summary>

- In a service method annotated with `@Transactional`, changes to a loaded
  entity are written at commit (dirty checking); an explicit call to the
  method `save` also works.
- `active` of type `Boolean` (the wrapper class) in the request DTO: `null` means
  "not sent".

</details>

---

## Step 2d - Delete a listing   CORE

**Outcome** — The endpoint `DELETE /listings/{id}` answers the HTTP status
code **204** (*No Content*) with no body; every endpoint then answers the
status code **404** (*Not Found*) for this listing.

**Why this step** — A success does not always carry a body: **204** says
"done, nothing to return". In this API, deleting an unknown id is an error,
not a silent success, so that a client can tell a typo from a deletion; other
APIs answer 204 again, both choices exist.

### Build it

1. **Implement** the method `delete` in the interface `ListingService` and the
   class `ListingServiceImpl`: load the listing with the method `findById`,
   then delete it.
   → Spring Data's method `deleteById` does nothing on an unknown id: without the
   load, a typo gets 204.
2. **Implement** the endpoint `DELETE /listings/{id}` in the class
   `ListingController`, answering **204**.
   → A `void` controller method answers the status code **200** with an
   empty body; 204 has to be declared.

### Expected behavior

| Method | Path | Success | Errors |
|---|---|---|---|
| DELETE | `/listings/{id}` | **204**, no body | 404, 401 |

- After the `DELETE` request, `GET /listings/{id}` → **404**,
  and a second `DELETE` request → **404**.

### Verify

- [ ] Bruno, folder `Step 2d - Delete`: every test is green

<details>
<summary><strong>If you are stuck</strong></summary>

- The annotation `@ResponseStatus(HttpStatus.NO_CONTENT)` on the method, or
  `ResponseEntity.noContent().build()`.

</details>

---

## Step 2e - Search listings   CORE

**Outcome** — The endpoint `GET /listings` answers the HTTP status code
**200** (*OK*) and one page of listings (20 by default),
filtered by the optional `category` and `maxPrice`.

**Why this step** — A collection endpoint never returns the whole table: the
database filters and pages, and the page has a stable JSON shape that clients
can rely on.

### How it fits

```mermaid
flowchart LR
    req(["GET /listings<br/>?category · maxPrice · page · size"]) --> ctl["<b>ListingController</b><br/>Pageable · item 3"] --> svc["<b>ListingService</b><br/>item 2"] --> repo["<b>ListingRepository</b><br/>one query · item 1"] --> db[("listing")]
    ctl -. "Page of DTOs" .-> json["<b>{content, page}</b><br/>VIA_DTO · item 4"]
    classDef todo fill:#fde68a,stroke:#b45309,stroke-width:2px,color:#111
    class ctl,svc,repo,json todo
```

### Build it

1. **Add** to `domain/repository/ListingRepository.java` a paginated query
   that applies the optional `category` and `maxPrice` filters.
   → Filtering and paging in SQL: the database returns one page, not the
   whole table for Java to sort through.
2. **Add** the method `list` to the interface `ListingService` and implement
   it in the class `ListingServiceImpl`: the two filters and a `Pageable`
   object in, a page of listings out.
   → The skeleton's interface has no list method; Step 3 adds the hidden
   listings rule here.
3. **Implement** the endpoint `GET /listings` in the class `ListingController`:
   - a parameter of type `Pageable` with a default size of 20;
   - the two optional filters;
   - a page of response DTOs (instead of the skeleton's `List`).

   → Without the parameter of type `Pageable`, the list has no paging and no
   default size.
4. **Annotate** the class `ListingsApplication` (or a `@Configuration` class) with
   `@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)`.
   → Serializing Spring's class `PageImpl` as-is gives a JSON shape that may
   change between versions (Spring logs a WARN). `VIA_DTO` gives the stable
   `{content, page}` shape used in `Verify`.

### Expected behavior

| Method | Path | Success | Errors |
|---|---|---|---|
| GET | `/listings` | **200**, a page | 401 |

- A page has the shape `{ "content": [...], "page": { "size", "number",
  "totalElements", "totalPages" } }`.
- The default `size` is 20; `?page=0&size=2` is honored.
- `?category=SPORTS` and `?maxPrice=400` (inclusive) filter the list and
  combine; a missing parameter applies no filter.

### Verify

- [ ] Bruno, folder `Step 2e - Search`: every test is green

<details>
<summary><strong>If you are stuck</strong></summary>

- Optional filters: one annotation `@Query` with `(:category IS NULL OR …)`
  clauses, or a Spring Data `Specification`. Derived queries need one method
  per filter combination. Reference:
  <https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/query-methods-details.html>
- The annotation `@PageableDefault(size = 20)` on the parameter of type
  `Pageable` sets the default.
- The method `Page.map(ListingResponseDto::from)` converts the page without
  losing its metadata.

</details>

---

## Step 3 - Access rules: public reads, owner-only writes, hidden listings   CORE

**Outcome** — Anyone reads active listings without an account; only the
**owner** updates or deletes, the others get the HTTP status code **403**
(*Forbidden*); a hidden listing is visible to its owner only, and every read
or write of it by someone else answers the status code **404** (*Not Found*).

**Why this step** — Authentication answers *who are you*; authorization
answers *what may you do*. They are checked in two different places, because
the second one needs data (the listing's owner) that only the database has.

### How it fits

```mermaid
flowchart LR
    req(["request"]) --> sc["<b>security chain</b> · group A<br/><i>may anyone call this?</i>"]
    sc -- "no credentials" --> e401["401"]
    sc --> ctl["controller"] --> svc["<b>service</b> · group B<br/><i>may THIS caller touch THIS listing?</i>"]
    svc -- "hidden" --> e404["404"]
    svc -- "not owner" --> e403["403"]
    svc --> repo["repository"]
    classDef todo fill:#fde68a,stroke:#b45309,stroke-width:2px,color:#111
    classDef err fill:#fecaca,stroke:#b91c1c,color:#111
    class sc,svc todo
    class e401,e403,e404 err
```

### Build it

**A. Who may call an endpoint (security chain)**

1. **Modify** the method `securityFilterChain` of `config/SecurityConfig.java`:
   - permit anonymous `GET` requests on `/listings` and `/listings/**`;
   - require the role `SELLER` for `POST`, `PUT`, `DELETE` requests on
     `/listings/**`;
   - keep the existing public endpoints.

   → Today the rule `anyRequest().authenticated()` rejects every visitor with the
   status code 401 (*Unauthorized*).
2. **Modify** the same chain — make the session policy **stateless**.
   → Basic resends the credentials on every request; a session only adds
   server state and a `JSESSIONID` cookie nobody uses.

> **Checkpoint** — in Bruno, folder `Step 3 - Access rules`, send
> `Anonymous reads the list - 200` (no credentials → status code **200**)
> and `No session cookie` (no `Set-Cookie` header).

**B. What this caller may do on this listing (service)**

3. **Modify** the class `ListingServiceImpl` — in the methods `update` and
   `delete`, throw the exception `AccessDeniedException` when the caller is
   not the owner.
   → The security chain cannot know the owner without loading the listing;
   the service has it.
4. **Add** to the class `GlobalExceptionHandler` a handler that maps
   `AccessDeniedException` to **403**, returning a problem
   detail like the 404 handler of Step 2b.
   → `AccessDeniedException` is not a Spring MVC exception: the base class
   does not map it, and the catch-all turns it into the status code **500**.
5. **Modify** the list and read paths (service + repository):
   - exclude `active = false` listings unless the caller is their owner;
   - a hidden listing read by a non-owner throws the exception
     `ResourceNotFoundException`;
   - `update` and `delete` load the listing through the same rule, before the
     owner check.

   → Status code **404**, not 403: a non-owner must not even learn that the
   listing exists, not even by trying to write it.
6. **Modify** the class `ListingController` — accept an anonymous caller on
   the `GET` endpoints (caller id = `null`).
   → The service needs to know there is no caller to apply item 5.

### Expected behavior

| Client | `GET /listings` | `GET /listings/{id}` active | `GET /listings/{id}` hidden | `POST` | `PUT` / `DELETE` own | `PUT` / `DELETE` other's |
|---|---|---|---|---|---|---|
| Anonymous | **200** | **200** | **404** | **401** | — | **401** |
| bob (SELLER, not owner) | **200** | **200** | **404** | **201** | — | **403** (**404** if hidden) |
| alice (SELLER, owner) | **200** | **200** | **200** | **201** | **200** / **204** | — |

- The list returned to anonymous and to bob contains **no** hidden listing; the
  list returned to alice contains her hidden listings.
- A write is checked in this order; the first failing check gives the status:

```mermaid
flowchart LR
    w(["PUT / DELETE<br/>/listings/{id}"]) --> a{"valid Basic<br/>credentials?"}
    a -- "no" --> e401["401<br/><i>security chain</i>"]
    a -- "yes" --> b{"listing exists and is<br/>visible to the caller?"}
    b -- "no: unknown, or hidden<br/>and caller not owner" --> e404["404<br/><i>service</i>"]
    b -- "yes" --> c{"caller is<br/>the owner?"}
    c -- "no" --> e403["403<br/><i>service</i>"]
    c -- "yes" --> ok["200 / 204"]
    classDef err fill:#fecaca,stroke:#b91c1c,color:#111
    class e401,e403,e404 err
```

- `/auth/register`, `/actuator/health`, `/actuator/info`, `/actuator/metrics`,
  `/v3/api-docs/**`, `/swagger-ui/**` stay public.
- No response sets a `JSESSIONID` cookie.

### Verify

- [ ] Bruno, folder `Step 3 - Access rules`: every test is green (one request per cell of the table, the hidden listing, no session cookie)
- [ ] Bruno, folders `Step 2a - Create` to `Step 2e - Search`: still green (they run as alice, the owner)

<details>
<summary><strong>If you are stuck</strong></summary>

- The method `requestMatchers(HttpMethod.GET, …)` restricts a rule to one HTTP
  method; rules are evaluated top to bottom, first match wins. The method
  `hasRole("SELLER")` adds the `ROLE_` prefix itself. Reference:
  <https://docs.spring.io/spring-security/reference/7.1/servlet/authorization/authorize-http-requests.html>
- The method `sessionManagement(…)` and `SessionCreationPolicy.STATELESS`.
- Hidden listings in the list: a query with `active = true OR owner.id =
  :callerId`.
- With an anonymous caller, the controller parameter of type `Authentication`
  is `null`.

</details>

---

## Step 4 - Content negotiation (JSON + XML)   BONUS

**Outcome** — The same endpoints read and write `application/json` or
`application/xml` according to the `Content-Type` and `Accept` headers; an
unsupported type answers the HTTP status code **415** (*Unsupported Media
Type*) or **406** (*Not Acceptable*); error bodies stay
`application/problem+json`.

**Why this step** — One resource, several representations: the client chooses
the format, not the server. Clients in other languages or legacy systems can
consume the API without an adapter, and the controller code does not change.
The representation is part of the contract, though: a Java class name must
not leak into it.

### How it fits

```mermaid
flowchart LR
    body(["request body"]) --> cin["<b>converter</b><br/>chosen by Content-Type<br/><i>JSON; XML after item 1</i>"] --> ctl["DTO → controller → DTO"] --> cout["<b>converter</b><br/>chosen by Accept<br/><i>JSON; XML after item 1</i>"] --> resp(["response"])
    cin -. "no match" .-> e415["415"]
    cout -. "no match" .-> e406["406"]
    e415 & e406 --> adv["<b>GlobalExceptionHandler</b><br/><i>provided, base class</i>"]
    classDef todo fill:#fde68a,stroke:#b45309,stroke-width:2px,color:#111
    classDef err fill:#fecaca,stroke:#b91c1c,color:#111
    class cin,cout todo
    class e415,e406 err
```

### Build it

**A. A second converter**

1. **Add** the Jackson 3 XML dependency to `pom.xml` (block in
   [`README.md`, "Dependencies added during the TP"](README.md); the why is in
   Appendix B), then rebuild.
   → Spring Boot registers the XML converter only when the Jackson XML module
   is on the classpath.

> **Checkpoint** — Bruno, request `Read as XML` of the folder `Step 4`: status
> code 200 and an XML body whose root element is `<ListingResponseDto>`; its
> last test, about `<listing>`, stays red until item 2.

**B. A contract, not a class name**

2. **Annotate** the class `ListingResponseDto` so that its XML root element is
   `<listing>`.
   → By default the root element is the class name: renaming the class, or
   returning the V2 DTO of Step 6b, would change the XML that clients parse.
   The JSON has no root element, so it does not change.

### Expected behavior

| Request | Status | Response body |
|---|---|---|
| `POST /listings`, `Content-Type: application/json` | **201** | JSON |
| `POST /listings`, `Content-Type: application/xml` | **201** | JSON by default; XML with `Accept: application/xml` |
| `GET /listings/{id}`, `Accept: application/xml` | **200** | XML |
| `GET /listings/{id}`, `Accept: application/json` | **200** | JSON |
| `POST /listings`, `Content-Type: application/octet-stream` | **415** | problem detail |
| `GET /listings/{id}`, `Accept: text/csv` | **406** | problem detail |
| `GET /listings/999999`, `Accept: application/xml` | **404** | problem detail |

- Both formats carry the same field names and values; XML element names are
  the Java property names (`<title>`, `<price>`).
- The XML root element of a listing is `<listing>`, in V1 and in V2 (the V2
  DTO inherits it). The root name of a request is ignored. A page keeps the
  name Spring gives it (`<PageImpl>`).
- Error bodies stay `application/problem+json`, for an XML or a `text/csv`
  client too. The status codes 415 and 406 come from the base class of
  `GlobalExceptionHandler`: no handler to write.

### Verify

- [ ] Bruno, folder `Step 4 - JSON and XML (bonus)`: every test is green, the `Content-Type` of each response included
- [ ] `grep -n "dataformat-xml" pom.xml` → one `tools.jackson.dataformat` dependency, no `<version>`

<details>
<summary><strong>If you are stuck</strong></summary>

- Spring Boot 4 uses **Jackson 3**: the XML module is
  `tools.jackson.dataformat:jackson-dataformat-xml`. The Jackson 2 artifact
  (`com.fasterxml.jackson.dataformat`) is **not** picked up by Boot 4's
  auto-configuration.
- An XML request answered with **415**: the module is missing, or it is the
  Jackson 2 one.
- The annotation `@JacksonXmlRootElement(localName = …)`, from the package
  `tools.jackson.dataformat.xml.annotation` (Jackson 3; the Jackson 2 one is
  in `com.fasterxml.jackson.dataformat.xml.annotation` and is ignored).
- Reference:
  <https://docs.spring.io/spring-boot/4.1/reference/web/servlet.html>

</details>

---

## Step 5 - Schema evolution (V2 columns)   CORE

**Outcome** — The `listing` table has 7 new nullable columns, added by one
**additive** Liquibase changelog; existing data and the V1 API are unchanged.

**Why this step** — In production the database is shared by running clients
and already holds data: you cannot drop and recreate it. Schema changes are
shipped as small, additive migrations, separately from the API changes that
use them (Step 6b).

### Build it

1. **Create** `src/main/resources/db/changelog/v1.1-v2-fields.yaml`: one
   `addColumn` changeSet on `listing`, with these columns, all nullable:
   - `negotiable` (BOOLEAN)
   - `street_address` (VARCHAR 255)
   - `city` (VARCHAR 100)
   - `postal_code` (VARCHAR 20)
   - `country` (VARCHAR 100)
   - `latitude` (DOUBLE)
   - `longitude` (DOUBLE)

   → These are the columns V2 needs. They are nullable because existing rows
   have no value for them: a `NOT NULL` column would make the migration fail
   on a non-empty table.
2. **Add** its `include` to `db.changelog-master.yaml`, **after**
   `v1.0.2-listing.yaml` (replace the commented line).
   → Order matters: the changeSets run in the order of the master.
3. **Modify** `domain/entity/Listing.java` — map the 7 attributes
   (`negotiable`, `streetAddress`, `city`, `postalCode`, `country`, `latitude`,
   `longitude`) with fluent setters.
   → Step 6b reads and writes them. The V1 DTOs do not expose them, so the V1
   API does not change.
4. **Rebuild** and restart **without** `down -v`.
   → This is the actual test of an additive migration: it runs on the data
   you created in Steps 1-3, and that data survives.

### Expected behavior

- At startup, Liquibase walks the master in order and applies only what
  `databasechangelog` does not list yet:

```mermaid
flowchart LR
    subgraph applied["already applied: skipped"]
        f1["v1.0-init.yaml"] --> f2["v1.0.1-identity.yaml"] --> f3["v1.0.2-listing.yaml<br/><i>Step 2a</i>"]
    end
    subgraph pending["new: applied"]
        f4["<b>v1.1-v2-fields.yaml</b><br/><i>Step 5</i>"]
    end
    m(["db.changelog-master.yaml"]) --> f1
    f3 --> f4
    classDef todo fill:#fde68a,stroke:#b45309,stroke-width:2px,color:#111
    class f4 todo
```

- Rows created before the migration have `NULL` in the 7 new columns.
- No existing column is modified or dropped.
- The V1 API answers exactly as before: no new field in any response.

### Verify

- [ ] Bruno, folder `Step 5 - V2 columns`: every test is green
- [ ] Adminer, table `listing`, *Show structure*: the 7 new columns, all nullable
- [ ] Restart on the existing data, then the Bruno folders `Step 2a` to `Step 3` are still green ([`docs/verification.md` §2](docs/verification.md))

<details>
<summary><strong>If you are stuck</strong></summary>

- An attribute mapped in the entity without its Liquibase column fails at the
  first query (`ddl-auto: none`).
- Column names are snake_case (`street_address`); the annotation `@Column(name
  = …)` maps them to the camelCase attributes.
- A mistake in an applied changeSet is fixed by a **new** changeSet, never by
  editing the old one.

</details>

---

## Step 6a - Version routing and deprecation   CORE

**Outcome** — The query parameter `?version=V1|V2` selects the version
(default V1); V1 responses announce their deprecation; `?version=V99` answers
the HTTP status code **400** (*Bad Request*).

**Why this step** — An API cannot change its contract under existing clients.
Versioning lets V1 clients keep working, unchanged, while V2 adds fields; the
deprecation headers tell V1 clients, in a machine-readable way, when V1 ends.

### Build it

1. **Implement** `config/ApiVersioningConfig.java`: override the method
   `configureApiVersioning(ApiVersionConfigurer)` with
   - the version read from the query parameter `version`;
   - the supported versions `1` and `2`;
   - the default version `1`.

   → This tells Spring where to read the version and what to do without one.
   Default `1` means existing clients, which send no parameter, keep the V1
   contract.
2. **Configure** in the same method a deprecation handler for version `1`:
   - deprecation date `2026-01-01T00:00:00Z`;
   - sunset date `2027-01-01T00:00:00Z`.

   → It produces the `Deprecation` and `Sunset` headers; without it, V1
   clients get no warning before V1 is removed.
3. **Add** to the class `GlobalExceptionHandler` a handler for Spring's
   exception `InvalidApiVersionException` that adds the member
   `availableVersions` to the problem detail.
   → The base class already answers **400**, but the client does not learn
   which versions exist. An extra member is how RFC 9457 carries data that
   is specific to one error.

### Expected behavior

| Request | Version served |
|---|---|
| no `version` parameter | V1 |
| `?version=V1`, `?version=v1`, `?version=1` | V1 |
| `?version=V2`, `?version=v2`, `?version=2` | V2 (same body as V1 until Step 6b) |
| `?version=V99` | **400**, problem detail with `"availableVersions":["V1","V2"]` |

- Every V1 response carries:
  - `Deprecation: @1767225600` (RFC 9745, the deprecation date as epoch
    seconds);
  - `Sunset: Fri, 1 Jan 2027 00:00:00 GMT` (RFC 8594).
- V2 responses carry neither.
- Non-versioned endpoints (`/auth/*`) resolve to the default version and may
  carry the same headers; this is expected.

### Verify

- [ ] Bruno, folder `Step 6a - Versioning`: every test is green (`Unknown version - 400`: `?version=V99` → **400**, a problem detail with `availableVersions`)

<details>
<summary><strong>If you are stuck</strong></summary>

- Spring Framework 7 has **native** API versioning: the default version and
  the 400 on an unsupported version come with the configuration; you do not
  write a filter. Reference:
  <https://docs.spring.io/spring-framework/reference/7.0/web/webmvc-versioning.html>
- The default version parser accepts an optional `v`/`V` prefix: `V2` is parsed
  as `2.0.0`.
- Deprecation headers: the class `StandardApiVersionDeprecationHandler`
  (`org.springframework.web.accept`) and its method `configureVersion("1")`.
- Map Spring's `InvalidApiVersionException`, not a class of your own with the
  same name. It implements the interface `ErrorResponse`: its method
  `getBody()` returns the problem detail Spring built, and the method
  `setProperty(...)` adds a member. A handler for this exact class wins over
  the inherited one.

</details>

---

## Step 6b - The V2 contract   CORE

**Outcome** — V2 exposes `negotiable` to everyone and the private fields to
the owner only; a V1 write never erases V2 data; two OpenAPI documents are
published.

**Why this step** — A new version is a new contract on the same business
rules: only the DTOs change. Old and new clients share the data, so a V1
client must never destroy what a V2 client wrote.

### How it fits

```mermaid
flowchart TD
    req(["GET /listings?version=2"]) --> ver["<b>Spring versioning</b> · ApiVersioningConfig, Step 6a<br/><i>reads ?version, default 1, unknown → InvalidApiVersionException<br/>adds Deprecation / Sunset to V1 responses</i>"]
    ver -- "version 1" --> v1["<b>ListingController</b><br/>method declared version = #quot;1#quot;<br/><i>V1 DTOs (Step 2a)</i>"]
    ver -- "version 2" --> v2["<b>ListingController</b><br/>method declared version = #quot;2#quot;<br/><i>V2 DTOs: private fields null for non-owners</i>"]
    v1 & v2 --> svc["<b>ListingService</b><br/><i>same rules for both versions</i>"]
    classDef todo fill:#fde68a,stroke:#b45309,stroke-width:2px,color:#111
    class v2 todo
```

### Build it

**A. The V2 contract**

1. **Create** the V2 DTOs (or extend the V1 ones):
   - the V2 request adds `negotiable`, `streetAddress`, `city`, `postalCode`,
     `country`, `latitude`, `longitude`;
   - the V2 response adds the same fields and `active`;
   - the V2 response factory leaves the private fields `null` for a non-owner.

   → The difference between versions is a difference of contract, so it lives
   in the DTOs. A `null` field is dropped from the JSON (`non_null` in
   `application.yml`), which is how non-owners do not see private fields.
2. **Modify** the class `ListingController` — declare each endpoint for
   version `1` and version `2` (`version` attribute of the mapping
   annotations), in one controller or two.
   → This is how Spring routes `?version=2` to the V2 method.
3. **Modify** the class `ListingServiceImpl` — a V1 write never modifies the
   V2 columns.
   → A V1 client does not know the V2 fields exist. If its `PUT` requests
   erased them, old clients would destroy the data of new ones.

> **Checkpoint** — as alice, a `GET /listings/{id}?version=V2` request → the
> body has `active`.

**B. Documentation**

4. **Create** `config/OpenApiConfig.java` with two springdoc `GroupedOpenApi`
   beans:
   - group `listings-v1`, title `Listings API V1`;
   - group `listings-v2`, title `Listings API V2`.

   → One document per contract: V1 and V2 client developers each read only
   their own version.

### Expected behavior

| Field | V1, anyone | V2, anonymous or non-owner | V2, owner |
|---|:--:|:--:|:--:|
| `id`, `title`, `description`, `price`, `category`, `creationDate` | ✓ | ✓ | ✓ |
| `negotiable` | — | ✓ | ✓ |
| `active`, `streetAddress`, `city`, `postalCode`, `country`, `latitude`, `longitude` | — | — | ✓ |

- The V2 `POST` and `PUT` endpoints accept the V2 fields. What each `PUT`
  request writes:

```mermaid
flowchart LR
    v1(["PUT ?version=1"]) -- "replaces" --> c1
    v2(["PUT ?version=2"]) -- "replaces" --> c1
    v2 -- "updates present fields<br/>(absent or null = unchanged)" --> c2
    v1 -. "never touches" .-> c2
    subgraph row["listing row"]
        c1["V1 columns<br/>title, description, price, category<br/><i>active: unchanged if absent</i>"]
        c2["V2 columns<br/>negotiable, street_address, city,<br/>postal_code, country, latitude, longitude"]
    end
```

- Pagination, filters, ownership (status code 403), and hidden listings
  (status code 404) behave the same in V1 and V2.
- `/v3/api-docs/listings-v1` and `/v3/api-docs/listings-v2` return two
  documents with distinct titles; each lists only its own version's operations.
  The ungrouped `/v3/api-docs` merges both (V2 operations override V1 ones on
  the same path): use the group URLs.

### Verify

- [ ] Bruno, folder `Step 6b - V2 contract`: every test is green (the V1 update that keeps the address included)
- [ ] Swagger UI, list *Select a definition*: the two groups `listings-v1` and `listings-v2`, each with its own operations

<details>
<summary><strong>If you are stuck</strong></summary>

- Declare mappings with `version = "1"` and `version = "2"`.
- springdoc: V1 and V2 share the **same paths**, so the method `pathsToMatch`
  cannot separate them. Use the methods `addOpenApiMethodFilter` (inspect the
  mapping's `version`) and `addOpenApiCustomizer` (set the title). Reference:
  <https://springdoc.org/#groups>

</details>

---

## Step 7 - Geolocation (GPS enrichment)   BONUS

**Outcome** — A V2 `POST` or `PUT` request with a `streetAddress` resolves
`latitude` / `longitude` through Nominatim; when Nominatim fails or is slow,
the write still succeeds within the timeouts, with null coordinates and a WARN
log line.

**Why this step** — Calling an external service makes your API depend on
something you do not control. You learn to isolate that dependency behind an
interface, to bound its cost (timeout), and to degrade gracefully when it
fails.

### How it fits

```mermaid
flowchart TD
    svc["<b>ListingServiceImpl</b>"] -- "error, timeout (3 s),<br/>or no result" --> fb["WARN log<br/>null coordinates<br/>save anyway"]
    svc --> port["<b>GeocodingPort</b><br/><i>interface, yours</i>"]
    ad["<b>NominatimGeocodingAdapter</b><br/><i>RestClient, timeouts</i>"] -. "implements" .-> port
    mock["in tests:<br/>a mock of the port"] -. "implements" .-> port
    ad -- "HTTP" --> nom(["Nominatim"])
    classDef todo fill:#fde68a,stroke:#b45309,stroke-width:2px,color:#111
    class svc,port,ad,fb todo
```

### Build it

1. **Create** a port `application/port/GeocodingPort.java` — one method that
   takes an address and returns optional coordinates.
   → The service depends on this interface, not on Nominatim: tests mock it,
   and another geocoder would be one new adapter, with no service change.
2. **Create** an adapter, e.g.
   `infrastructure/geo/NominatimGeocodingAdapter.java`:
   - an instance of the class `RestClient` on `listings.geo.endpoint`;
   - connect and read timeouts from `listings.geo.timeout-ms`;
   - a `User-Agent` header naming the app;
   - the call `GET /search?format=json&limit=1&q={address}` (Appendix A).

   → Without timeouts, a slow Nominatim blocks the request thread far beyond
   3 s. The `User-Agent` is required by Nominatim's usage policy.
3. **Modify** the class `ListingServiceImpl`, on a V2 `POST` or `PUT` request
   with a non-blank `streetAddress`:
   - call the port and store the result (it replaces any `latitude` /
     `longitude` sent in the same request);
   - on failure or no result, log a WARN with the address and the reason,
     store `null` coordinates, and continue.

   → Geocoding enriches the listing; it is not a condition for saving it. Its
   failure must not fail the update. The WARN is the only trace for the
   operator.

### Expected behavior

| Situation | Status | Coordinates | Log |
|---|---|---|---|
| Address found by Nominatim | **200** / **201** | set | — |
| Nominatim error, timeout, or empty result | **200** / **201** | `null` | one WARN with address and reason |
| No `streetAddress` in the request | **200** / **201** | from the request (`PUT`: unchanged if absent); no outbound call | — |

- Maximum delay added to the response (`timeout-ms: 3000`):
  - a Nominatim that accepts the connection and never answers: about 3 s
    (read timeout);
  - an unreachable Nominatim: about 3 s (connect timeout).

### Verify

- [ ] `grep -n "Timeout" src/main/java/com/app/listings/infrastructure/geo/*.java` → connect and read timeouts set from the property
- [ ] Bruno, folder `Step 7 - Geolocation (bonus)`: every test is green (real Nominatim)
- [ ] With the slow geocoder of [`docs/verification.md` §3](docs/verification.md): Bruno, folder `Step 7 - Geolocation timeout (bonus, needs slow-geo)`, every test is green (status code 200 in less than 4 s, no coordinates), and one WARN with `Read timed out` in the logs

<details>
<summary><strong>If you are stuck</strong></summary>

- The method `RestClient.builder()` with a `SimpleClientHttpRequestFactory`
  (methods `setConnectTimeout`, `setReadTimeout`). Reference:
  <https://docs.spring.io/spring-framework/reference/7.0/integration/rest-clients.html>
- The response is a JSON **array**; `lat` / `lon` are **strings** (Appendix A).
- Catch the exception `RestClientException` around the call.
- Optional extension: retry failed enrichments later (retry with backoff, a
  re-sync endpoint, or a pending queue). Document the choice in the README.

</details>

---

## Step 8 - Metrics   CORE

**Outcome** — The Micrometer counter `listings.creations` is readable at
`/actuator/metrics/listings.creations` from startup and increases by 1 on every
successful listing creation.

**Why this step** — Logs tell you what happened to one request; metrics tell
you how the service behaves over time. A business counter is the simplest
proof that the service does its job, and the Monitoring TP builds dashboards
and alerts on it.

### Build it

1. **Modify** the class `ListingServiceImpl` — inject the interface
   `MeterRegistry` and register the counter `listings.creations` once, at
   construction.
   → A counter created on first use does not exist before the first creation:
   the endpoint answers the status code 404 and a dashboard shows no series.
2. **Modify** the method `create` of `ListingServiceImpl` — increment the
   counter after the listing is saved.
   → Counting after the save counts listings that exist, not attempts that
   failed.

### Expected behavior

- Right after startup, `GET /actuator/metrics/listings.creations` → status
  code **200**, value `0.0`.
- Each status code **201** of the endpoint `POST /listings` (V1 or V2) adds 1.
  A status code 401, 422, or 400 adds nothing.
- The metric lists the tag `application` with the value `listings` in
  `availableTags` (already configured: `management.metrics.tags.application`).

### Verify

- [ ] Bruno, folder `Step 8 - Metrics`: every test is green
- [ ] After a restart, the request `Counter exists` alone shows `0.0` ([`docs/verification.md` §4](docs/verification.md))

<details>
<summary><strong>If you are stuck</strong></summary>

- `Counter.builder(...).register(registry)` in the constructor.
- Why `listings.creations` and not `listings.created`: in the Prometheus
  format (Monitoring TP), `_created` is a reserved suffix. Micrometer strips
  it, and `listings.created` would be published as `listings_total`.
- Reference:
  <https://docs.spring.io/spring-boot/4.1/reference/actuator/metrics.html>

</details>

---

## Step 9 - Distance search   BONUS

**Outcome** — In V2, the endpoint `GET /listings?lat=…&lng=…&radius=…`
returns the listings within `radius` km of the point; invalid parameters and
V1 requests answer the HTTP status code **400** (*Bad Request*).

**Why this step** — A new feature that exists only in one version of the
contract, with input that must be validated before any computation. You also
choose, and justify, where a computation runs (Java or SQL).

### Build it

**A. Input**

1. **Modify** the V2 list endpoint of `ListingController` to accept the
   optional parameters `lat`, `lng`, `radius`:
   - all three: distance search;
   - none: the normal list;
   - one or two: **400**, by throwing the exception
     `MissingServletRequestParameterException` for the first missing one.

   → A partial set is ambiguous (a point without a radius); rejecting it is
   clearer than guessing. Spring raises nothing by itself here: the
   parameters are optional.
2. **Validate** the parameters:
   - `radius` is an integer ≥ 1;
   - `lat` is in [-90, 90];
   - `lng` is in [-180, 180].

   → Impossible coordinates are rejected before any computation.
3. **Modify** the V1 list endpoint — declare the three parameters and reject
   any of them with **400** (e.g. the annotation `@Null`, which raises
   the exception `HandlerMethodValidationException`).
   → The feature belongs to the V2 contract. If V1 silently ignored the
   parameters, it would return the whole list and mislead the client.

**B. Search**

4. **Implement** the search in the service (or the repository) — exclude
   listings without coordinates; keep the visibility rules of Steps 3 and 6.
   → A new query path must not bypass existing rules: no hidden listing, no
   private field for non-owners.
5. **Document** your approach in the README (in-memory Haversine, SQL formula,
   bounding box, …) and its limits.
   → The trade-off (precision, performance with many listings) is part of the
   oral.

### Expected behavior

| Request | Status |
|---|---|
| `?version=V2&lat=48.86&lng=2.35&radius=5` | **200**, only listings with coordinates within 5 km |
| `?version=V2&lat=48.86` (incomplete) | **400** |
| `?version=V2&lat=48.86&lng=2.35&radius=0` or `radius=0.5` | **400** |
| `?version=V2&lat=91&lng=2.35&radius=5` | **400** |
| `?version=V1&lat=48.86&lng=2.35&radius=5` | **400** (not available in V1) |

- Optional: results sorted by distance, closest first.

### Verify

- [ ] Bruno, folder `Step 9 - Distance search (bonus)`: every test is green
- [ ] The README contains a paragraph justifying the approach

<details>
<summary><strong>If you are stuck</strong></summary>

- Haversine distance: `2 R asin(sqrt(sin²(Δφ/2) + cos φ1 cos φ2 sin²(Δλ/2)))`,
  `R = 6371` km. PostGIS is not required.
- `radius=0.5` on an `Integer` parameter raises the exception
  `MethodArgumentTypeMismatchException`; the annotations `@Min` /
  `@DecimalMax` / `@Null` on parameters raise
  `HandlerMethodValidationException`.
- `new MissingServletRequestParameterException("radius", "Integer")` builds
  the "missing" case.
- These three exceptions come from Spring MVC: the base class of
  `GlobalExceptionHandler` already maps them to **400**, with no handler to
  write.

</details>

---

## Step 10 - Final integration   DELIVERY

**Outcome** — The repository builds green, runs from a clean clone with one
command, and documents what you built and why.

**Why this step** — Work that only runs on your machine, with your database,
is not delivered. This step proves the project works for someone else, from
scratch.

### Build it

1. **Remove** every `Not implemented yet` stub and `TODO` comment from
   `src/main/java`.
   → A remaining stub is a status code 500 waiting for a client.
2. **Update** `README.md` with:
   - how to run;
   - every endpoint with one example (JSON, and XML if Step 4 is done);
   - versioning usage;
   - the GPS fallback (if Step 7 is done);
   - metrics;
   - your technical choices (one line each).

   → It is how someone else runs and evaluates your work without reading the
   code.
3. **Rebuild** from scratch:
   1. `docker compose down -v`;
   2. `docker compose up -d --build`;
   3. replay the core `Verify` lists.

   → Proves that the migrations run on an empty database, not only on the one
   you built step by step.

### Final checks

- [ ] `mvn clean verify` → `BUILD SUCCESS` ([`docs/verification.md` §5](docs/verification.md))
- [ ] On a fresh database, Bruno: `Setup - accounts`, then every folder of the core steps (1, 2a-2e, 3, 5, 6a, 6b, 8) and of the bonus steps you did: every test is green; later steps must not have broken earlier ones
- [ ] `grep -rnE "TODO|Not implemented|UnsupportedOperationException" src/main/java` → no output
- [ ] Adminer, on a fresh database: the tables `app_user`, `listing`, `databasechangelog`, `databasechangeloglock`
- [ ] `docker compose logs listings-api | grep -E " ERROR "` → no output since the last boot
- [ ] The README covers the points of Build it, item 2

<details>
<summary><strong>If you are stuck</strong></summary>

- `mvn clean verify` needs a PostgreSQL on `localhost:5435`, and a JDK 27 on
  the host. Without one, use the container command in
  [`README.md`, "Build & test"](README.md).
- A changeSet edited after it was applied blocks the start on a non-empty
  database (`checksum` error) but passes on a fresh one: test both.

</details>

---

## Deliverables

| Item | Detail |
|---|---|
| Git repository (pair) | clean history, meaningful commits |
| `mvn clean verify` | green |
| `README.md` | complete (Step 10, Build it, item 2) |
| Oral | 10 min (architecture, key decisions, demo) + 5 min Q&A |

---

## Appendix A — Nominatim (geocoding)

Free public geocoder (OpenStreetMap), used in Step 7.

- Base URL: `https://nominatim.openstreetmap.org` (property
  `listings.geo.endpoint`, overridable with `LISTINGS_GEO_ENDPOINT`).
- Endpoint: `GET /search?format=json&limit=1&q={address}` (`q` URL-encoded;
  street + city + country gives the best results).
- Response: a JSON array; `lat` / `lon` are **strings**.

  ```json
  [
    {
      "place_id": 78,
      "lat": "48.85340613427995",
      "lon": "2.3488002225875854",
      "display_name": "Paris, France"
    }
  ]
  ```

- An empty array or a non-2xx status means "no result" (Step 7 fallback).
- Usage policy: at most 1 request per second, and a `User-Agent` identifying
  the application. <https://operations.osmfoundation.org/policies/nominatim/>

## Appendix B — XML support (Step 4)

| Coordinates | `tools.jackson.dataformat:jackson-dataformat-xml` (version managed by the Spring Boot BOM) |
|---|---|
| Why | `spring-boot-starter-web` ships the Jackson **JSON** converter only. With this module on the classpath, Spring Boot registers the Jackson **XML** converter as well. Its annotations (`@JacksonXmlRootElement`) name the XML elements where the defaults leak a Java name. |
| Why this groupId | Spring Boot 4 uses **Jackson 3** (`tools.jackson.*`). The Jackson 2 module (`com.fasterxml.jackson.dataformat`) is not used by Boot 4's auto-configuration. |
| Additive | it adds one converter; JSON behavior is unchanged. |

The `pom.xml` block to paste is in [`README.md`](README.md). It is the only
dependency the exercise asks you to add.

## Appendix C — Status codes

Every status of the `Expected behavior` tables, the exception behind it, and
who maps it. Each response is a problem detail (*Conventions*). In the
*Where* column, **base class** means `ResponseEntityExceptionHandler`, which
the provided `GlobalExceptionHandler` extends: nothing to write.

| Status | Trigger | Mechanism | Where |
|---|---|---|---|
| 400 | Malformed JSON body, unknown enum value (Steps 2a, 2c) | `HttpMessageNotReadableException` | base class |
| 400 | Unknown API version, e.g. `?version=V99` (Step 6a) | Spring's `org.springframework.web.accept.InvalidApiVersionException` | base class; you add `availableVersions` (Step 6a) |
| 400 | Incomplete distance parameters (Step 9) | `MissingServletRequestParameterException`, thrown by your controller | base class |
| 400 | Invalid distance parameters, or any of them in V1 (Step 9); non-numeric id such as `/listings/abc` | `MethodArgumentTypeMismatchException`, `HandlerMethodValidationException` | base class |
| 401 | Missing or invalid Basic credentials | Spring Security (the request never reaches your controller) | provided |
| 403 | Authenticated non-owner `PUT` / `DELETE` (Step 3) | `org.springframework.security.access.AccessDeniedException` | you add it (Step 3) |
| 404 | Unknown listing (Steps 2b-2d); hidden listing read or written by a non-owner (Step 3) | your `ResourceNotFoundException` (`com.app.listings.domain.exception`) | you add it (Step 2b) |
| 404 | Unknown path (authenticated caller) | `NoResourceFoundException` | base class |
| 405 | Unsupported method, e.g. `PATCH /listings/1` | `HttpRequestMethodNotSupportedException` | base class |
| 406 | `Accept` type not supported, e.g. `text/csv` (Step 4) | `HttpMediaTypeNotAcceptableException` | base class |
| 409 | Email already registered (Step 1) | `EmailAlreadyExistsException` | provided |
| 415 | `Content-Type` not supported, e.g. `application/octet-stream` (Step 4) | `HttpMediaTypeNotSupportedException` | base class |
| 422 | DTO validation errors, with a `fields` map (Steps 1, 2a, 2c) | `MethodArgumentNotValidException` (Spring's default is 400) | provided, overridden to 422 |
| 500 | Unexpected error | catch-all `@ExceptionHandler(Exception.class)` | provided |
