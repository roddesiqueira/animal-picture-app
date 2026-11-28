# Animal Picture App

A Spring Boot microservice that fetches random pictures of cats, dogs and bears from public APIs, stores them in an embedded database and serves them through a REST API and a minimal web UI.

Java 21 · Spring Boot 4.2 · Maven · H2 (embedded) · Flyway · Docker

## Run it

With Docker (nothing else needed, the app is compiled inside the image):

```bash
docker compose up --build
```

Without Docker (needs Java 21 or newer; Maven and the database need no setup):

```bash
./mvnw spring-boot:run
```

Then open <http://localhost:8080>. Swagger UI is at `/swagger-ui.html`.

- **Port 8080 in use?** `APP_PORT=9090 docker compose up --build`, or `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=9090`.
- **As a jar:** `./mvnw package`, then `java -jar target/animal-pictures-0.0.1-SNAPSHOT.jar`. The `java` command must be 21+ as well (`java -version`).
- **Data:** `./data/` locally, the volume `picture-data` in Docker (`docker compose down -v` deletes it). Locally there is an H2 console at `/h2-console` (JDBC URL `jdbc:h2:file:./data/animal-pictures`, user `sa`, no password).
- **Windows:** `mvnw.cmd` is included but untested; this was developed on macOS.

## API

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/animals/{animal}/pictures?count=N` | Fetches `N` random pictures (1–5, default 1) and stores them. Returns `201` with their metadata. |
| `GET` | `/api/animals/{animal}/pictures/latest` | Metadata of the last stored picture of that animal. |
| `GET` | `/api/animals/{animal}/pictures/latest/image` | The last stored picture of that animal, as an image. |
| `GET` | `/api/pictures/{id}/image` | The image of any stored picture. |

`animal` is `cat`, `dog` or `bear`.

```bash
curl -X POST "http://localhost:8080/api/animals/bear/pictures?count=3"
curl http://localhost:8080/api/animals/bear/pictures/latest
curl -o bear.jpg http://localhost:8080/api/animals/bear/pictures/latest/image
```

Errors are problem details (RFC 9457): `400` for an unknown animal or a `count` outside 1–5, `404` when nothing is stored yet, `502` when every source of that animal failed.

## Design decisions

**Fallback sources.** Two of the three APIs from the challenge were down, so each animal has an ordered list of sources in `application.yml`. Fallbacks come from the [public-apis](https://github.com/public-apis/public-apis) list, except cataas, which is a last resort.

| Animal | Challenge API | Fallbacks | Status when tested |
|---|---|---|---|
| Cat | placekitten.com | The Cat API, then cataas.com | placekitten down |
| Dog | place.dog | dog.ceo | place.dog down |
| Bear | placebear.com | – | up |

A source fails on an HTTP error, a timeout, a response that is not an image, or an image over 10 MB. Adding or swapping an API is a configuration change.

**Sources that are down are tried last.** After a failure, a source moves to the end of its list for 60 seconds. Otherwise every cat request waited for placekitten's connect timeout and took 4–5 s. It is moved, not skipped, so a request never fails without trying every source.

**Random bears.** placebear picks the picture from the requested size, so the height is random between 300 and 330 px. Its catalogue is small (this range reaches 12 photos), so repeats are expected.

**What is stored.** The image bytes, plus the source and the exact URL they came from. The latest picture stays available even if the external API goes down.

**Embedded H2 in both modes.** The challenge asks not to assume a local database, so H2 in file mode is used with and without Docker. Flyway owns the schema.

**All or nothing, in parallel.** Pictures are downloaded in parallel (virtual threads) before touching the database. If one can't be fetched from any source, nothing is stored and the API returns `502`.

**Minimal UI.** Static HTML and plain JavaScript on the same REST API. The CSS is reused from a personal project.

## Tests

```bash
./mvnw verify
```

24 tests: unit, web layer, and integration against H2 and Flyway. The external APIs are simulated, so the build never depends on the internet.

```bash
./mvnw verify -Plive
```

Checks the real APIs, on demand. It fails only if an animal can't be served at all; a single source that is down is reported as a warning. When last run, placekitten and place.dog were down and everything else worked.

## With more time

- A real circuit breaker (e.g. Resilience4j) and metrics on the fallback rate: today cats and dogs are only served thanks to a fallback, which is a silent incident.
- The live checks on a schedule in CI.
- Timeout tests against a real local HTTP server (WireMock).
- A second source for bears.
- PostgreSQL and a Helm chart for more than one instance; images in an object store.
- A listing endpoint with pagination, and a retention policy.

---

Time spent: a little over two hours in total (under 2 h 20 min), including a short review pass after the first version (cooldown for failed sources, configurable port, non-failing live checks).

Developed with the help of an AI coding assistant; design decisions and trade-offs were made by me.
