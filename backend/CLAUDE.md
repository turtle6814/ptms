# backend/CLAUDE.md

Spring Boot 4.0.2 / Java 21 API. Read the root `CLAUDE.md` first — the four rules there apply.

## Package layout — this is the rule agents break

Base package: `com.example.backend`. Code is organized **by feature, then by layer**:

```
com/example/backend/
  auth/        controller/ dto/{request,response}/ service/ service/impl/
  event/       controller/ dto/{request,response}/ entity/ mapper/ repository/ service/ service/impl/
  match/       controller/ dto/{request,response}/ entity/ mapper/ repository/ service/ service/impl/
  tournament/  controller/ dto/{request,response}/ entity/ mapper/ repository/ service/ service/impl/
  user/        controller/ dto/{request,response}/ entity/ mapper/ repository/ service/ service/impl/

  base/        BaseService — generic CRUD + ownership/admin checks
  config/      AppConfig (ModelMapper bean), SecurityConfig, WebSocketConfig, RoleAccountSeeder
  dto/         ApiResponse<T> — the shared response envelope, used by every controller
  enums/       BracketSlot BracketType EventFormat EventStatus MatchStatus MatchType Role SourceType
  exception/   Typed exceptions + GlobalExceptionHandler
  security/    AuthTokenFilter, JwtUtils, UserDetailsServiceImpl
  utils/       Pure static helpers: the three bracket generators, StandingsCalculator, PhoneNumberNormalizer
  validation/  ScoreRules.validate(...) — pure score-legality rules
```

⚠️ **Two different classes are named `ScoreRules`**: `match/dto/ScoreRules` is the mutable
target/winByTwo/cap payload, and `validation/ScoreRules` is the static validator. `MatchServiceImpl`
imports the DTO and fully-qualifies the validator. Do not "fix" this by merging them or changing an
import without reading both.

**There is no root-level `service/`, `service/impl/`, `entity/`, `repository/`, or `controller/`
package, and there must not be one.** A new domain concept either belongs to an existing feature
folder or gets a new one with the same internal shape. Cross-feature imports are normal and fine
(`MatchServiceImpl` imports from `event.*`); do not create a "shared" package to avoid them.

Tests mirror the main tree: `src/test/java/com/example/backend/<feature>/service/impl/XTest.java`,
plus `utils/` and `validation/` tests for the pure helpers.

## Naming — follow it exactly

| Kind | Pattern | Example |
|---|---|---|
| Request DTO | `<Verb><Noun>Request` in `dto/request/` | `CreateEventRequest`, `ScoreUpdateRequest` |
| Response DTO | `<Noun>Response` in `dto/response/` | `EventResponse`, `PoolStandingResponse` |
| Service | interface `XService` + `impl/XServiceImpl` | `EventService` / `EventServiceImpl` |
| Mapper | `XMapper`, a `@Component` with `toResponse(...)` | `EventMapper.toResponse(event)` |
| Repository | `XRepository extends JpaRepository<X, UUID>` | `MatchRepository` |
| Migration | `V<n>__snake_case_description.sql` | `V16__event_referees.sql` |

Never write `...DTO` — that naming was migrated away from. All ids are `UUID`.

## Conventions

**Controllers** are thin. They validate, delegate to the service, and wrap in `ApiResponse`:

```java
@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
public class EventController {
    private final EventService eventService;

    @PostMapping
    public ResponseEntity<ApiResponse<EventResponse>> createEvent(
            @Valid @RequestBody CreateEventRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(eventService.createEvent(request, authentication.getName())));
    }
}
```

- **Every** endpoint returns `ResponseEntity<ApiResponse<T>>`. Never a bare DTO.
- The caller's identity is passed down as `authentication.getName()` (a `String username`), which
  is the last parameter of the service method. Services do not read the SecurityContext.
- `@Valid` on every request body; validation constraints live on the request DTO.
- All endpoints are under `/api/v1/**`.

**Dependency injection** is constructor-based. Use `@RequiredArgsConstructor` where the class has
no superclass; write the constructor explicitly when the class extends `BaseService` (it must call
`super(...)`).

**Services** extend `BaseService<Entity, UUID, Response>` and implement their interface:

```java
public class EventServiceImpl extends BaseService<Event, UUID, EventResponse> implements EventService {
    public EventServiceImpl(EventRepository repo, /* ... */ EventMapper eventMapper) {
        super(repo, eventMapper::toResponse, "Event", userRepository);
    }
}
```

`BaseService` gives you `findByIdOrThrow`, `getById`, `findAll`, `save`, `deleteById`,
`isAdmin(username)`, and `verifyOwnership(tournament, username)` (which admin-bypasses). **Use
them.** Do not re-declare a private `verifyOwnership` in a subclass — that shadowing bug was
already fixed once and must not come back. `MatchServiceImpl.verifyMatchAccess` is the one
deliberate exception: matches allow owner **or** admin **or** assigned referee.

**Errors:** throw the typed exceptions in `exception/` — `NotFoundException` (404),
`ForbiddenException` (403), `ValidationException` (422), `UnauthorizedException` (401),
`UserAlreadyExistsException` (409). `GlobalExceptionHandler` maps them to `ApiResponse.error(...)`.
Never throw bare `RuntimeException` in new code — it falls through to a generic 400. (Some older
call sites still do; fix them only when the task already touches that line.)

**Mapping:** entity → response goes through the feature's `*Mapper` component. `ModelMapper`
(bean in `AppConfig`) is used *inside* mappers and for request → entity; `EventMapper` also does
substantial manual assembly (sorting pools/teams/matches deterministically, grouping bracket
matches into rounds, computing standings via `StandingsCalculator`). A new field on an
entity/response usually needs wiring in the mapper too — check before assuming auto-mapping.

**Transactions:** `@Transactional` on the service method for any multi-write operation
(`createEvent`, `updateScore`, `recordForfeit`). Read-only listing methods use
`@Transactional(readOnly = true)` where lazy loading is involved.

**Pure logic goes in `utils/` or `validation/`** as a `final` class with a private constructor and
static methods, taking and returning plain objects with **no repository access**. That is what
makes the bracket math unit-testable without a database. Keep it that way.

## Schema: Flyway is the source of truth

- `spring.jpa.hibernate.ddl-auto=validate`. Hibernate never creates or alters anything; it only
  checks entities against the live schema and **fails boot**, naming the mismatched column.
- Migrations live in `src/main/resources/db/migration/`, currently `V1`..`V16`.
- **A schema change is always two edits: a new `V<n>__*.sql` file AND the matching entity change.**
  One without the other breaks boot.
- One logical schema change per migration file (see `V6`/`V7`/`V8`).
- `baseline-on-migrate=true` with `baseline-version=1`, so an existing database adopts `V1` without
  re-running it.
- Never edit a migration that has been applied anywhere. Add a new one.
- FKs that should cascade use `ON DELETE CASCADE` in SQL (precedent: `V13`).

## Security model

JWT, stateless. `AuthTokenFilter` runs before `UsernamePasswordAuthenticationFilter` and validates
the Bearer token via `JwtUtils`. Login is by **phone number**, not username
(`PhoneNumberNormalizer` normalizes it).

Roles (`enums/Role`): `ADMIN`, `ORGANIZER`, `REFEREE`, `USER`.

- `USER` — default at signup. Gets nothing beyond the public reads.
- `ORGANIZER` — may create tournaments; edit rights are still ownership-based
  (`Tournament.owner`).
- `REFEREE` — assigned **per Event** via the `event_referees` join table; may score any match in
  that event.
- `ADMIN` — bypasses every ownership check; the only role that can change another user's role.

Public, unauthenticated GETs are deliberately narrow — only `/tournaments/{id}`,
`/tournaments/{id}/events`, `/events/{id}`. **List endpoints are not public.** This is what backs
the public viewer page without exposing an organizer's full tournament list. Do not widen it
casually.

`SecurityConfig` also permits the SPA paths and static assets for the single-jar deployment. Adding
a frontend route means adding it to that permit list.

`security/RateLimiter` caps auth attempts at 5 per 60s per key and is applied in `AuthController`
(signup/login). It is an in-memory `ConcurrentHashMap` — fine for one instance, not shared across
replicas. Keep new auth-adjacent endpoints behind it.

`RoleAccountSeeder` seeds one dev account per role on boot: phone numbers `0900000001`–`0900000004`
(`admin`/`organizer`/`referee`/`user`), passwords `Admin@123`/`Organizer@123`/`Referee@123`/`User@123`.

## API documentation — one of these two is a trap

- **`/swagger-ui/**` and `/v3/api-docs/**`** (springdoc, both permitted in `SecurityConfig`) are
  generated from the annotations at runtime. Accurate by construction.
- **`src/main/resources/api/openapi-spec.yaml`** is a hand-written 1100-line file that **nothing
  loads** — not springdoc, not the frontend, not the build. It has drifted: its own tag description
  still calls an Event the "container for tournaments", which is the pre-swap model, backwards from
  the current `Tournament → Event` relationship.

**The controllers are the source of truth for the API.** Do not generate code from that yaml, and
do not cite it as a spec. If a task needs it correct, updating or deleting it is its own change.

## The tournament domain

This is the real complexity. There is no external design doc — this section is it.

### Event formats (`enums/EventFormat`)

| Format | Bracket built by | Shape |
|---|---|---|
| `POOL_TO_ELIMINATION` | `BracketGenerator` | Pools → single-elim winners bracket + 3rd-place match |
| `ROUND_ROBIN_ONLY` | *(none)* | Pool play only; event goes straight to `COMPLETED` |
| `POOL_TO_SERIES_AB` | `SeriesAbBracketGenerator` | Winners bracket + an independent "B" bracket seeded from round-1 losers only |
| `POOL_TO_DOUBLE_ELIMINATION` | `DoubleElimBracketGenerator` | Winners + losers brackets, 2-game grand final with reset |

### Event creation (`EventServiceImpl.createEvent`)

Creates the Event, its Pools and Teams, then generates **all** matches up front:

1. Teams are saved **before** pools — `PoolEntry.team` needs a non-transient `Team` for its FK.
2. Round-robin per pool via the Berger/circle method, with a `null` dummy team for odd counts
   (that pairing is skipped, producing the bye).
3. The whole elimination bracket is created as **placeholder matches with no teams yet**, plus
   `BracketSlotSource` rows describing where each empty slot's team will come from.
4. Scoring rules are stamped onto each match at generation time. Defaults: pool stage 11 / win-by-2
   / cap 15; playoff stage 15 / win-by-2 / cap 21. Overridable per stage on the create request.

### Seeding and advancement — read this before touching bracket code

The bracket is **explicitly wired, not computed from position parity.** Two mechanisms:

- **`BracketSlotSource`** rows connect an empty bracket slot to its source: either a pool + rank
  (`SourceType.POOL_RANK`) or a global wildcard rank (`SourceType.WILDCARD`). When a pool finishes,
  `MatchServiceImpl.seedBracketSlot` fills every slot pointing at that pool+rank.
- **`winnerNextMatch` / `winnerNextSlot` / `loserNextMatch` / `loserNextSlot`** on `Match` are
  explicit edges wired at generation time. Advancement just follows the pointer
  (`MatchServiceImpl.route`). Nothing recomputes `(pos+1)/2` at runtime.

So: **changing bracket topology means changing the generator, not the advancement code.** If a
team ends up in the wrong slot, the bug is almost always in the generator's wiring.

Round-1 cross-seeding pairs rank `r` against rank `advancementPerPool + 1 - r` across *neighboring*
pools, with pools sorted by name for stability. Wildcards have no home pool, so they pair off
against each other in extra round-1 matches.

The generators **deliberately throw `IllegalStateException`** for topologies that would need a
round-1 bye (odd `advancementPerPool` with an odd pool count; odd `wildcardCount`; a non-power-of-two
round-1 for double elimination). These are known, documented scope cuts. Do not paper over them
with a silent fallback — either implement real bye support as its own planned change, or leave the
throw.

### Score submission cascade (`MatchServiceImpl.updateScore` / `recordForfeit`)

1. `verifyMatchAccess` — admin, tournament owner, or assigned referee.
2. `validation.ScoreRules.validate` — no negatives, no ties, must reach target, must not exceed
   cap, win-by-two unless the cap is hit.
3. Set scores/winner/status, `saveAndFlush`.
4. `advanceTournamentState`:
   - **Pool match** → if every match in the pool is finished, mark the pool complete, recompute
     standings from scratch with `StandingsCalculator`, seed the top `advancementPerPool` finishers
     into their bracket slots. Once *every* pool is complete, rank all non-advancing finishers
     globally to fill wildcard slots.
   - **Bracket match** → route winner and loser along their explicit edges. A *structural bye*
     (target match has exactly one incoming winner edge) auto-completes and recurses. Double-elim
     grand-final game 1 is special-cased: if the winners'-bracket champion wins it, game 2 is set
     to `SKIPPED`.
5. `updateEventStatus` — `POOL_PLAY` → `ELIMINATION` (or straight to `COMPLETED` for
   `ROUND_ROBIN_ONLY`) → `COMPLETED`. The 3rd-place match is excluded from the completion check.

Standings are **always recomputed from matches**, never stored — the `pool_standings` table was
dropped in `V9` precisely to remove drift. Tiebreak order: wins → head-to-head → point
differential → points for → team name. Cross-pool wildcard ranking skips head-to-head (pools rarely
share opponents).

`advanceTournamentState` currently swallows exceptions and prints to stderr so a score update never
fails. That is a known wart — do not extend the pattern.

### Real-time broadcast

`WebSocketConfig`: in-memory STOMP broker on `/topic`, app prefix `/app`, endpoint `/ws`, no SockJS.

**Broadcasting happens in `MatchController`, not the service.** After a mutation it re-reads the
full event and publishes it to `/topic/event/{eventId}`. Follow that placement: services stay
transport-agnostic. Clients replace their event state wholesale, so always publish the **whole**
updated event, never a partial diff.

## Tests

`src/test/java/...` mirrors main. Service tests per feature, plus pure-logic tests for
`utils/` and `validation/`, plus `BracketAdvancementTest` (end-to-end bracket characterization) and
`BackendIntegrationTest`.

Only the four `@SpringBootTest` classes need a database — `BackendApplicationTests`,
`BackendIntegrationTest`, `BracketAdvancementTest`, `CorsConfigurationTest`. Everything else is
pure or Mockito-based and runs on a JDK alone. Root `CLAUDE.md` has both invocations; the short
version is that the no-DB subset is the loop you should live in, and the full suite runs against
the opt-in `db-test` compose service (port 5433), **never** the `db` service.

Those four have no test profile, no `@Transactional`, and no cleanup, so they write permanently to
whatever database they connect to. If you add a `@SpringBootTest`, you inherit that; prefer not to.

Prefer adding cases to the pure-logic tests (`BracketGeneratorTest`, `DoubleElimBracketGeneratorTest`,
`SeriesAbBracketGeneratorTest`, `StandingsCalculatorTest`, `ScoreRulesTest`) — they are fast and need
no database, which is the whole reason that logic lives in `utils/` with no repository access. Keeping
new logic pure is how the fast loop stays useful.

When you fix a bug, add the regression test in the same change.
