# CLAUDE.md

Guidance for Claude Code working in this repository.

`backend/CLAUDE.md` and `frontend/CLAUDE.md` carry the detailed rules for each side and are
loaded automatically when you work in those directories. **Read the one for the area you are
touching before writing code.**

---

## The four rules

**1. Plan before you code.**
Anything beyond a one-file fix goes through the superpowers SDD flow (see *Workflow* below) and
is approved by the user before implementation starts. Do not start editing because the task
"seems small".

**2. Match the structure that exists. This is the rule that gets broken most.**
This repo has a specific, consistent shape. Before adding *any* file, find the nearest existing
example of that kind of file and copy its placement, naming, and wiring. Do not introduce a
second way of doing something that already has one way. Concretely:

- Backend code goes in a **feature folder** (`auth/`, `event/`, `match/`, `tournament/`,
  `user/`), never in a flat `service/` or `dto/` layer at the root package.
- Frontend pages and components live in **their own folder with a co-located `.css` file**.
- New shared logic goes in the existing home for it (`utils/`, `base/`, `enums/`,
  `exception/`), not in a new top-level package.

**3. Never invent project context.**
Do not reference a class, endpoint, column, config key, or file you have not read in this repo.
If you need something that does not exist, say so and ask — do not write code against an
imagined API. If a doc (including this one) contradicts the code, **the code wins**; say so.

**4. Minimal change.**
Touch only what the task requires. State what you are changing and why before you change it. No
drive-by renames, reformatting, or refactors of untouched code. Propose larger refactors as
their own plan.

---

## What this is

**PTMS** — Pickleball Tournament Management System.

A `Tournament` is the top-level, single-owner container. It holds one or more `Event`s (a
division / bracket). Each Event holds `Pool`s of `Team`s, plays a round-robin inside each pool,
then feeds pool finishers into a generated elimination bracket. Organizers and assigned referees
enter scores; the bracket advances itself; spectators watch a public read-only page that updates
over WebSocket.

| Layer | Stack |
|---|---|
| Backend | Spring Boot 4.0.2, Java 21, Spring Security (JWT), JPA/Hibernate, Flyway, PostgreSQL |
| Frontend | React 19 + TypeScript, Vite 7, React Router 7, axios |
| Real-time | STOMP over raw WebSocket at `/ws` (no SockJS) |
| Styling | Hand-written CSS, co-located per component. No UI framework. |
| Deploy | Render, single Docker image (root `Dockerfile`) + managed Postgres |

---

## Repo map

```
backend/          Spring Boot API. Feature-folder packages. See backend/CLAUDE.md.
frontend/         React SPA (Vite). See frontend/CLAUDE.md.
docker-compose.yml  LOCAL DEV ONLY: db + backend + frontend as three services.
Dockerfile        PRODUCTION: builds frontend, copies dist into Spring static, single jar.
render.yaml       Render deploy (one docker web service + managed Postgres).
.env              Local secrets (gitignored). See .env.example for required keys.
docs/             Plans and specs. GITIGNORED — local only, never pushed.
testsprite_tests/ Generated test-tool output. Gitignored. Not a source of truth.
```

---

## Commands

Requires a root `.env` (copy `.env.example`).

**Git Bash on Windows: the JDK is not on PATH.** Every Maven command needs a `JAVA_HOME` prefix:
`JAVA_HOME="/c/Program Files/Java/jdk-21.0.10"` (the `"C:\Program Files\..."` form also works).
The examples below include it — keep it.

### Running

```bash
docker compose up --build        # full stack: db + backend:8080 + frontend:3000
docker compose logs -f backend   # tail Spring Boot logs
docker compose down              # stop; add --remove-orphans if an old `app` service lingers
```

```bash
cd frontend
npm run dev      # Vite dev server on 5173, talks to :8080 per .env.development
npm run build    # tsc -b && vite build  <- this IS the type check; there is no test runner
npm run lint     # eslint
```

To run the backend outside Docker, all six env vars must be set (see below) and Postgres must be
up: `docker compose up -d db`, then `./mvnw spring-boot:run` with the same env prefix as the test
command.

### Testing

**`./mvnw test` does not read `.env`.** Docker Compose reads that file; Maven does not, and there
is no dotenv dependency. Run bare and Spring fails on an unresolved `${DB_HOST}` placeholder — a
config error that looks like a connection error. Pass the env on the command line.

The suite is two different things:

| | Needs | Which |
|---|---|---|
| Pure / Mockito | JDK only | everything in `utils/`, `validation/`, `base/`, and the four `*ServiceImplTest` |
| `@SpringBootTest` | Postgres + all six env vars | `BackendApplicationTests`, `BackendIntegrationTest`, `BracketAdvancementTest`, `CorsConfigurationTest` |

**Fast loop — no database, no env, seconds.** Use this while iterating; it covers all the bracket,
standings and score-rule logic:

```bash
cd backend
JAVA_HOME="/c/Program Files/Java/jdk-21.0.10" ./mvnw test \
  -Dtest='!BackendApplicationTests,!BackendIntegrationTest,!BracketAdvancementTest,!CorsConfigurationTest'
```

Defined by exclusion, so a new pure test is picked up automatically.

**Full suite — against the throwaway test database, never your dev one:**

```bash
docker compose --profile test up -d db-test     # port 5433, opt-in, wiped by `compose down`

cd backend
JAVA_HOME="/c/Program Files/Java/jdk-21.0.10" \
DB_HOST=localhost DB_PORT=5433 DB_NAME=pickleball_tms_test \
DB_USER=postgres DB_PASSWORD=postgres \
JWT_SECRET=dGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQtdGVzdA== \
./mvnw test
```

⚠️ **Never point the full suite at the `db` service.** The four `@SpringBootTest` classes have no
test profile, no `@Transactional`, and no cleanup — `BackendIntegrationTest` is an ordered MockMvc
sequence that creates real users and tournaments, and Flyway migrates whatever it connects to. It
writes permanently to its target database. That is what `db-test` exists for.

Single test: append `-Dtest=ClassName#method` to either command.

### Environment variables

`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET` — **none have defaults**;
the app will not boot without all six. Only `PORT` defaults (8080). Under Compose the `docker`
profile (`application-docker.properties`) hardcodes the datasource URL and username to the `db`
service, so only `DB_PASSWORD` and `JWT_SECRET` need to be in `.env`.

### Two topologies — do not confuse them

- *Local dev (compose):* three containers. `frontend/nginx.conf` reverse-proxies `/api/v1/*` and
  `/ws` to `backend:8080`, so the browser is same-origin and needs no `VITE_API_URL`.
- *Production (root `Dockerfile` / Render):* one process. The Vite build is copied into
  `backend/src/main/resources/static` and Spring serves both the SPA and the API.

There is **no `SpaForwardingController`**. In production, unknown paths are handled by Spring's
static resource handling plus the permit list in `SecurityConfig`. When you add a frontend route,
add it to `SecurityConfig`'s `permitAll` matchers.

---

## Workflow

Non-trivial work uses the **superpowers subagent-driven-development** flow:

1. Design → `docs/superpowers/specs/YYYY-MM-DD-<slug>-design.md` (context, decisions, the
   confirmed shape of the change). Skip the file only for a genuinely bounded change, and say so.
2. Plan → `docs/superpowers/plans/YYYY-MM-DD-<slug>.md`: goal, global constraints, then
   numbered tasks with `- [ ]` checkbox steps, each naming the files it touches and how to verify
   it. Each task must leave the app boot-able.
3. Get the user's approval on the plan, then execute it task-by-task with
   `superpowers:subagent-driven-development`.

The `docs/plans/` holds older plan-mode documents; read them for history, but
write new plans in `docs/superpowers/`.

`docs/` is gitignored, so a plan is a local working document — never assume a reviewer can see it
from the repo.

---

## Before you say it is done

- Backend change → tests actually run, actually green. The no-DB fast loop is the minimum; run
  the full suite (against `db-test`) if you touched anything Spring wires up. Do not claim a
  change works without running something.
- Frontend change → `npm run build` (this is the type check) and `npm run lint`.
- Schema change → a new Flyway migration **and** the matching entity change (see
  `backend/CLAUDE.md`); Hibernate runs `ddl-auto=validate` and boot fails on any mismatch.
- Say plainly what you verified and what you did not.

## Do not

- Do not commit or push unless asked.
- Do not add a dependency without asking first.
- Do not hardcode secrets, passwords, or JWT keys. They come from env vars.
- Do not edit an already-applied Flyway migration. Write a new one.
- Do not treat `testsprite_tests/` as spec or truth — it is generated, gitignored output.
