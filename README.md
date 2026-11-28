# Animal Picture App

A Spring Boot microservice that fetches random pictures of cats, dogs and bears from public APIs, stores them in an embedded database and serves them back through a REST API and a minimal web UI.

Java 21 · Spring Boot 4.2 · Maven · H2 (embedded) · Flyway · Docker

## Quick start

### With Docker

```bash
docker compose up --build
```

Open <http://localhost:8080>. Building the image only needs Docker: the application is compiled inside the image.
Pictures are stored in the named volume `picture-data`, so they survive restarts. `docker compose down` stops the app; `docker compose down -v` also deletes the stored pictures.

### Without Docker

Requires **Java 21 or newer**: both `JAVA_HOME` (used by the Maven Wrapper) and the `java` command (used to run the jar) must point to it. Check with `java -version`. Nothing else: the Maven Wrapper downloads Maven, and the database is embedded.

```bash
./mvnw spring-boot:run
```

On Windows use `mvnw.cmd spring-boot:run`. Alternatively, build and run the jar:

```bash
./mvnw package
java -jar target/animal-pictures-0.0.1-SNAPSHOT.jar
```

Pictures are stored in `./data/`. With an older JDK the build stops with a clear message instead of a class-version error.

Developed and tested on macOS. The Windows wrapper (`mvnw.cmd`) is included but has not been tested.

### Useful URLs

| What | URL |
|---|---|
| Web UI | <http://localhost:8080> |
| Swagger UI | <http://localhost:8080/swagger-ui.html> |
| OpenAPI spec | <http://localhost:8080/v3/api-docs> |
| Health | <http://localhost:8080/actuator/health> |
| H2 console (local run only) | <http://localhost:8080/h2-console> (JDBC URL `jdbc:h2:file:./data/animal-pictures`, user `sa`, empty password) |

## API

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/animals/{animal}/pictures?count=N` | Fetches `N` random pictures (1–5, default 1) and stores them. Returns `201` with their metadata. |
| `GET` | `/api/animals/{animal}/pictures/latest` | Metadata of the last stored picture of that animal. |
| `GET` | `/api/animals/{animal}/pictures/latest/image` | The last stored picture of that animal, as an image. |
| `GET` | `/api/pictures/{id}/image` | The image of any stored picture, with its real content type. |

`animal` is `cat`, `dog` or `bear` (case-insensitive).

```bash
curl -X POST "http://localhost:8080/api/animals/bear/pictures?count=3"
curl http://localhost:8080/api/animals/bear/pictures/latest
curl -o latest-bear.jpg http://localhost:8080/api/animals/bear/pictures/latest/image
curl -o bear.jpg http://localhost:8080/api/pictures/1/image
```

Metadata looks like this:

```json
{
  "id": 3,
  "animal": "bear",
  "source": "placebear",
  "sourceUrl": "https://placebear.com/400/310",
  "contentType": "image/jpeg",
  "createdAt": "2026-11-28T14:31:38.077755Z",
  "imageUrl": "/api/pictures/3/image"
}
```

Errors use the standard problem-detail format (RFC 9457, `application/problem+json`):

| Status | When |
|---|---|
| `400` | Unknown animal, or `count` outside 1–5 |
| `404` | No picture stored yet for that animal, or unknown picture id |
| `502` | Every source for that animal failed (the problem is upstream, not in this service) |

```json
{"title": "Bad Request", "status": 400, "detail": "Unknown animal 'unicorn'. Supported values: cat, dog, bear"}
```

## Design decisions

**Picture sources with fallback.** Each animal has an ordered list of sources in `application.yml`: the API from the challenge first, then alternatives. When writing this, two of the three original APIs were down, so today cats and dogs are actually served by a fallback:

| Animal | Primary (challenge) | Fallbacks, in order | Status when tested |
|---|---|---|---|
| Cat | placekitten.com | The Cat API, then cataas.com | placekitten down (HTTP 521) |
| Dog | place.dog | dog.ceo | place.dog down (HTTP 530) |
| Bear | placebear.com | – | placebear up |

As the challenge suggests, the fallbacks come from the [public-apis](https://github.com/public-apis/public-apis) list: The Cat API ("Cats", listed with an API key but usable without one at a low rate) and dog.ceo ("Dogs"). The list's other cat option, Shibe.Online, was down. cataas is not on the list; it is only a last resort in case The Cat API is unavailable or rate-limited.

A source counts as failed on an HTTP error, a timeout (3 s to connect, 5 s to read), a response that is not `image/*`, or an image over 10 MB. The next source is then tried, and each failure is logged as a `WARN` with its reason. There are two generic source types, so adding or swapping an API is a configuration change: `direct` (the URL returns the image) and `json` (the URL returns JSON with the image URL in a configurable field).

**Random bears from placebear.** placebear (like placekitten and place.dog) picks the image from the requested size: the same URL always returns the same picture, and query parameters are ignored. To get varied bears, the width is fixed at 400 px and the height is random between 300 and 330 px, so all pictures are practically the same size. placebear only has a small catalogue, though: sampling 131 different sizes returned about 18 distinct photos, and this size range reaches 12 of them (the same bear repeats every 12 px of height). Repeats are therefore expected; a second bear source would be needed for more variety.

**Stable URLs for cats.** cataas is used in its JSON mode, which returns the URL of the specific cat. Its plain `/cat` endpoint returns a different cat on every call, so that URL would not identify the stored picture.

**What is stored.** The image bytes and content type, plus the source name and the exact URL they were downloaded from, for traceability. Storing only the URL would not work with random endpoints, and the latest picture stays available even if the external API goes down.

**Embedded H2 in both modes.** The challenge asks not to assume a local database and to run both with and without containers. PostgreSQL alone would need a database running for the non-containerized setup, so H2 in file mode is used everywhere: `./data/` locally, a Docker volume in the container. The schema is owned by Flyway (`V1__create_picture.sql`); Hibernate only validates the mapping against it.

**API shape.** The animal is part of the path (`/api/animals/bear/pictures`), which keeps both endpoints symmetric and easy to call with curl. A flat alternative (`/api/pictures?animal=bear`) was considered as well. Metadata and image bytes are separate, so image URLs can be used directly in an `<img>` tag without base64 overhead. The last picture is available both ways: as metadata (`/latest`) and as the image itself (`/latest/image`).

**All or nothing.** If one of the requested pictures can't be fetched from any source, the remaining downloads are cancelled, nothing is stored and the API returns `502`. Partial success (storing what worked and reporting the rest) was considered, but it complicates the response for a rare case: with fallbacks, every source of an animal failing at once is unlikely.

**Parallel downloads.** Pictures are fetched in parallel, one virtual thread each (Java 21), so a request takes as long as the slowest download rather than the sum of all of them. Downloads happen before touching the database, so no transaction is held open during HTTP calls.

**No caching of images.** Image responses are sent with `Cache-Control: no-store`. They were first marked as immutable, but picture ids restart in every new database (local file vs Docker volume). A browser then showed a cached picture of a different animal under the same URL, so caching was removed. Static files are served with `no-cache` for a similar reason: every file in the jar carries the same fixed timestamp.

**Minimal UI.** A static HTML page with plain JavaScript that calls the same REST API, with no build step. The UI is intentionally minimal. Styling was reused from a previous personal project to avoid spending challenge time on CSS.

## Testing

```bash
./mvnw verify
```

22 tests, none of which call the real APIs (the build never depends on the internet):

- **Unit**: fallback order, download validation (HTTP errors, non-image responses, size limit), reading image URLs from JSON objects and lists, and the all-or-nothing and parallel behaviour of the service.
- **Web layer** (`@WebMvcTest`): status codes and problem-detail bodies.
- **Integration** (`@SpringBootTest` with H2 and Flyway): the full flow from `POST` to `latest` to the image bytes (by id and via `latest/image`), and a fallback from a failing primary to a JSON source. External APIs are simulated with `MockRestServiceServer`.

Timeouts are covered by configuration rather than by a test: the mock server does not open real connections, so it can't simulate a slow network. Tests are not run inside the Docker image build, to keep it fast.

### Live checks against the real APIs

Simulated APIs can't tell whether the real ones are still up or have changed their response format, so there is a separate set of checks that does call them. They are excluded from the normal build and meant to run on demand or on a schedule:

```bash
./mvnw verify -Plive
```

They check that every animal can still be served (through fallbacks if needed), and that every configured source works on its own, so a broken fallback is noticed even while another source covers for it. When last run, all three animals were served, and the two failures were the expected ones:

```
cat source placekitten is not working: HTTP 521
dog source place.dog is not working: HTTP 530
```

## What I would add with more time

- **Circuit breaker** (e.g. Resilience4j): today a source that is down is still called first on every request.
- **Metrics and alerts** on the fallback rate, `502` responses and latency per source. A fallback that is used all the time is a silent incident: today cats and dogs are only served thanks to it.
- **Scheduled live checks** in CI (the checks above exist, but nothing runs them automatically yet).
- **HTTP-level tests with WireMock**, a real local HTTP server, to test timeouts with real delays and the actual HTTP client.
- **A second source for bears**, e.g. Wikimedia Commons, both as a fallback and for more variety than placebear's small catalogue.
- **Partial success** as an option for multi-picture requests.
- **PostgreSQL and a Helm chart** to run several replicas on Kubernetes. Embedded H2 is fine for a single instance only.
- **Image storage** in an object store (e.g. S3) with only metadata in the database, if volumes grew.
- **A listing endpoint** with pagination, and a retention policy for old pictures.
- **A UI panel** showing the latest picture of each animal.

---

Developed with the help of an AI coding assistant; design decisions and trade-offs were made by me.
