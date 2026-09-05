# frontend/CLAUDE.md

React 19 + TypeScript SPA, built with Vite 7. Read the root `CLAUDE.md` first — the four rules
there apply.

## Structure — match it exactly

```
src/
  api/
    client.ts     axios instance + auth interceptor. Nothing else creates an axios instance.
    index.ts      every API call, one exported async function each. All network access goes here.
    types.ts      TypeScript mirrors of the backend DTOs.
  components/
    Foo/Foo.tsx + Foo/Foo.css     shared UI, one folder per component
    ProtectedRoute.tsx            (a few small ones sit flat; new UI components get a folder)
  context/
    AuthContext.tsx   provider
    useAuth.ts        the hook (kept in a separate file so Fast Refresh stays happy)
  hooks/            reusable hooks, e.g. useEventSubscription.ts
  pages/
    PageName/PageName.tsx + PageName.css    one folder per route
  utils/            pure helpers, e.g. eventStatus.ts, roleHome.ts
  App.tsx           all routes
  index.css         global styles / theme
```

**A new page is a folder under `pages/` with a co-located `.css`. A new shared component is a
folder under `components/` with a co-located `.css`.** Do not add a `styles/`, `features/`,
`services/`, or `store/` directory — none exists, and a second organizing scheme is exactly the
kind of drift to avoid.

Components are exported as **named** exports (`export function LoginPage()`), not default exports.
`App.tsx` imports them by name.

## Styling

Hand-written CSS in a co-located `ComponentName.css`, imported by the component. No CSS modules, no
styled-components, no Tailwind.

**`antd` is in `package.json` but imported nowhere — it is leftover. Do not use it.** If a task
seems to need a component library, say so and ask; do not start importing antd.

Theme tokens and global styles live in `src/index.css`.

## TypeScript

- Strongly typed throughout. **No `any`** without a written justification in the same change.
- `src/api/types.ts` mirrors the backend response DTOs. When a backend `*Response` changes, update
  the matching interface here in the same change — otherwise the SPA silently reads `undefined`.
  Its header comment says "Strictly matching OpenAPI Config" — ignore that. The checked-in
  `backend/src/main/resources/api/openapi-spec.yaml` is stale and unused; mirror the backend's
  actual `*Response` classes.
- `npm run build` runs `tsc -b` and is the type check. There is **no test runner configured**, so
  the build and lint are the only automated safety net. Run both.

## API access

Every call goes through a function in `src/api/index.ts`. Components never call axios directly.

The backend envelope is `ApiResponse<T> = { success, error, data }`, and `index.ts` wraps each call
so that **network errors come back as a resolved `{ success: false, error }` rather than a throw**
(`apiCall` + `apiErrorMessage`). Follow that pattern for new endpoints:

```ts
export async function createEvent(payload: CreateEventRequest): Promise<ApiResponse<Event>> {
    return apiCall(
        async () => (await client.post<ApiResponse<Event>>('/events', payload)).data,
        'Failed to create event'
    );
}
```

Callers therefore branch on `res.success`, they do not `try/catch`.

`client.ts` reads the JWT from `localStorage` under `pickleball_auth_token` and injects it as a
Bearer header. Base URL is `import.meta.env.VITE_API_URL` falling back to `/api/v1` — the fallback
is what makes the nginx same-origin setup work, so **do not remove it**.

## Auth and routing

`AuthContext` hydrates the user from `GET /auth/me` on mount using the stored token; `useAuth`
exposes `{ user, isAuthenticated, isLoading }`. Login is by **phone number**, not username.

Route guarding is `<ProtectedRoute allowedRoles={[...]}>` in `App.tsx`:

```tsx
<Route path="/admin" element={
  <ProtectedRoute allowedRoles={['ORGANIZER', 'ADMIN']}><AdminDashboard /></ProtectedRoute>
} />
```

Current routes: `/` landing, `/login`, `/signup`, `/admin` and `/setup` (ORGANIZER|ADMIN),
`/tournaments` and `/tournaments/:tournamentId` (ORGANIZER|ADMIN), `/referee` (REFEREE|ADMIN),
`/admin/users` (ADMIN), `/view/tournament/:tournamentId` (public), `*` → landing.

**Adding a route means two edits:** the `<Route>` in `App.tsx`, *and* the path in the backend's
`SecurityConfig` permit list — otherwise a hard refresh on that URL 401s in the single-jar
production deployment. `roleHome.ts` decides where a user lands after login; update it if you add a
role-specific home.

## Real-time

`useEventSubscription(selectedEvent, onUpdate)` wraps the STOMP subscription (`@stomp/stompjs`,
raw WebSocket, no SockJS). The backend publishes the **whole** updated event to
`/topic/event/{id}`, so handlers replace event state wholesale:

```ts
useEventSubscription(selectedEvent, (updated) => setSelectedEvent(updated));
```

Do not reimplement bracket or standings math on the client — the server is the only place that
computes it, and duplicating it is how the two drift apart. The client renders what it is given.

## Before you say it is done

- `npm run build` (type check) and `npm run lint`, both actually run.
- If the change touches a backend DTO, `src/api/types.ts` updated in the same change.
- If the change adds a route, `SecurityConfig` updated too.
