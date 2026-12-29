# Climb Training API

Spring Boot backend for a climbing training platform: coaches, athletes, periodized plans, scheduling and workout logging. See [SPEC.md](SPEC.md) for the full specification.

## Stack

Java 21 · Spring Boot 4.1 · Gradle 9 (wrapper) · PostgreSQL 17 · Flyway · springdoc-openapi · Testcontainers

## Commands

```bash
./gradlew build    # compile + test
./gradlew test     # tests only
./gradlew bootRun  # run locally (starts compose.yaml services when Docker is available)
```

Integration tests use Testcontainers and are **skipped when Docker is not available**; unit and web-slice tests always run. CI (`.github/workflows/climb-training.yml`) runs them with Docker and fails if any were skipped.

## Local services (`compose.yaml`)

| Service | Port | Notes |
|---|---|---|
| PostgreSQL | 5432 | db/user/password `climb_training` / `climb` / `climb` (local dev only) |
| Mailpit | 1025 (SMTP), 8025 (UI) | Inspect emails sent in dev |

Without Docker, point the app at any Postgres via `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`.

## Endpoints available now

| Endpoint | Auth |
|---|---|
| `POST /api/v1/auth/register` · `login` · `refresh` · `logout` | public |
| `POST /api/v1/auth/verify-email` · `password-reset/request` · `password-reset/confirm` | public |
| `POST /api/v1/auth/resend-verification` | bearer |
| `GET`, `PATCH /api/v1/me` | bearer |
| `GET`, `PUT`, `DELETE /api/v1/me/coach-profile` · `GET /api/v1/coach-specialities` | bearer |
| `POST`, `GET /api/v1/invites` · `POST /api/v1/invites/{id}/accept` · `decline` · `revoke` · `POST /api/v1/invites/redeem` | bearer |
| `GET /api/v1/me/coaches` · `GET /api/v1/me/clients` · `POST /api/v1/relationships/{id}/end` | bearer |
| `GET /api/v1/clients/{athleteId}` (active coaches only: profile, goals, events) | bearer |
| `GET`, `POST`, `PATCH`, `DELETE /api/v1/me/goals[/{id}]` · `/api/v1/me/events[/{id}]` | bearer |
| `GET /api/v1/adaptations` · `GET /api/v1/equipment` · `GET /api/v1/grade-systems` · `GET /api/v1/grade-systems/{id}/grades` | bearer |
| `GET`, `POST /api/v1/exercises` · `GET`, `PATCH`, `DELETE /api/v1/exercises/{id}` | bearer |
| `PUT /api/v1/exercises/{id}/instructions` · `adaptations` · `equipment` · `variations` · `body-areas` · `POST`, `DELETE /api/v1/exercises/{id}/videos[/{videoId}]` | bearer |
| `GET`, `POST /api/v1/athletes/{athleteId}/plans` · `GET`, `PATCH`, `DELETE /api/v1/plans/{planId}` | bearer |
| `POST /api/v1/plans/{planId}/phases` · `PATCH`, `DELETE /api/v1/phases/{id}` · `POST /api/v1/phases/{id}/reorder` · `POST /api/v1/phases/{id}/weeks` · `PATCH`, `DELETE /api/v1/weeks/{id}` | bearer |
| `POST /api/v1/weeks/{weekId}/sessions` · `GET`, `PATCH`, `DELETE /api/v1/sessions/{id}` · `POST /api/v1/sessions/{id}/prescriptions` · `PATCH`, `DELETE /api/v1/prescriptions/{id}` · `PUT /api/v1/prescriptions/{id}/sets` | bearer |
| `GET /api/v1/athletes/{athleteId}/schedule?from=&to=` · `POST /api/v1/scheduled-sessions/{id}/move` · `skip` | bearer |
| `GET`, `POST /api/v1/athletes/{athleteId}/actual-sessions` · `GET`, `PATCH`, `DELETE /api/v1/actual-sessions/{id}` | bearer |
| `GET /api/v1/actual-sessions/{id}/suggested-links` · `POST /api/v1/actual-sessions/{id}/links` · `DELETE /api/v1/actual-sessions/{id}/links/{scheduledSessionId}` | bearer |
| `POST /api/v1/actual-sessions/{id}/exercises` · `PATCH`, `DELETE /api/v1/actual-exercises/{id}` · `PUT /api/v1/actual-exercises/{id}/sets` · `GET /api/v1/scheduled-sessions/{id}/compliance` | bearer |
| `GET /api/v1/me/notifications?unreadOnly=` · `POST /api/v1/me/notifications/{id}/read` · `POST /api/v1/me/notifications/read-all` | bearer |
| `GET`, `POST /api/v1/me/climbs` · `GET`, `PATCH /api/v1/me/climbs/{id}` | bearer |
| `PUT /api/v1/actual-sessions/{id}/climbing` · `POST /api/v1/climbing-sessions/{id}/attempts` · `PATCH`, `DELETE /api/v1/attempts/{id}` | bearer |
| `GET`, `POST /api/v1/me/injuries` · `GET`, `PATCH`, `DELETE /api/v1/me/injuries/{id}` · `PUT /api/v1/me/injuries/{id}/visibility` | bearer |
| `GET`, `POST /api/v1/gyms?q=` (`?force=true`) · `GET`, `PATCH /api/v1/gyms/{id}` · `POST /api/v1/gyms/{id}/equipment` · `DELETE /api/v1/gyms/{id}/equipment/{code}` · `PUT /api/v1/gyms/{id}/circuit-grades` · `GET /api/v1/gyms/{id}/audit` | bearer |
| `GET`, `POST /api/v1/me/gyms` · `DELETE /api/v1/me/gyms/{gymId}` · `GET`, `POST /api/v1/me/equipment` · `DELETE /api/v1/me/equipment/{id}` | bearer |
| `POST /api/v1/admin/gyms/{id}/merge-into/{targetId}` · `POST /api/v1/admin/gyms/{id}/audit/{entryId}/revert` | admin |
| `GET /api/v1/exercises/{id}/substitutions?athleteId=&gymId=&limit=` | bearer |
| `GET`, `POST /api/v1/athletes/{athleteId}/performance-tests?exerciseId=` · `PATCH`, `DELETE /api/v1/performance-tests/{id}` | bearer |
| `GET /actuator/health`, `/swagger-ui.html`, `/v3/api-docs` | public |

Access tokens are HS256 JWTs (15 min). Refresh tokens rotate on every use; replaying an old one revokes the whole session family.

`PATCH` bodies leave omitted fields unchanged; for optional fields (e.g. a goal's `targetDate`) an explicit `null` clears the value.

Exercises: coaches create PRIVATE exercises in their own library; admins (`system_role = ADMIN`) create and edit GLOBAL ones. Deleting is a soft delete — the exercise leaves search but `GET /exercises/{id}` still resolves it. The global starter library (74 exercises) is seeded by the repeatable migration `R__exercise_library.sql`, which only inserts exercises whose slug is missing, so admin edits survive re-runs. Seeded exercises have no videos; add real links via the API. Kit variants follow SPEC §2: separate exercises when loads aren't comparable (barbell vs dumbbell bench press), otherwise one exercise listing alternative equipment.

Plans belong to the athlete; the athlete or an active coach can create one. Only the athlete and the plan's creator change phases/weeks (others get `403 plan-structure-forbidden`); any active coach can add sessions, but only a session's author edits it, and other coaches see it as a busy block (date, time, type, intensity, duration). Sessions dated before the athlete's local today are locked (`409 session-locked`). `DELETE /sessions/{id}` cancels rather than deletes. Ending a coaching relationship cancels that coach's upcoming sessions.

The schedule merges every plan's sessions for up to 366 days (cancelled ones left out); session responses include the `scheduledSessionId` that move and skip take. A session's author can move it to any date in the plan's weeks (re-planning it into another week if needed). The athlete can move anyone's session, but only within its week (`422 reschedule-outside-week`). Only the athlete skips; past sessions can be skipped even though they are locked.

Actual sessions record what really happened; only the athlete logs them. Their local date is the day they started in the session's timezone. Linking one to a scheduled session (`suggested-links` proposes same-day sessions first) marks it `COMPLETED` when every prescribed set has a logged set matched to it via `prescriptionSetId`, otherwise `PARTIAL`; either way the session is locked. Logging a different exercise against a prescription records a substitution (`substitutedFor`). Unlinking keeps the logged values but drops their prescription links. Coaches see only the exercises linked to sessions they can see in full; other actual sessions are busy blocks (date, times, location type, RPE). Climbing sessions and attempts are not built yet.

Notifications are written after the triggering change commits, each with a snapshot payload (`actor`, titles, dates). The types are:
- `INVITE_RECEIVED`, `INVITE_ACCEPTED`, `INVITE_DECLINED`;
- `RELATIONSHIP_ENDED`, sent to the party who didn't end it;
- `SESSION_ADDED`, when a coach adds a session to the athlete's schedule;
- `SESSION_MOVED`, when the athlete moves someone else's session;
- `SESSION_COMPLETED`, when the athlete links an actual to someone else's session;
- `SESSIONS_REMOVED`, with the count of upcoming sessions cancelled by offboarding.

The feed response includes `unread`, the total unread count.

Climbing (§4.6):
- **Climbs** belong to the user and are reused across sessions, so projects can be tracked.
- **Grades** are stored as entered and must suit the discipline: boulder and board climbs use the boulder scale, everything roped uses the route scale.
- **Responses** add `grade.display`, the closest grade in the viewer's preferred system for that scale (ties go to the lower grade).
- **Attempts** belong to an actual session's climbing part. A new climb can be described inline, and a `SEND` sets the climb's `sentAt` to the session's start the first time.
- **Coaches** see climbing on sessions linked to theirs.
- **Gym circuit grades** come with gyms.

Injuries are health data:
- The first one needs `healthDataConsent: true`, and the user response reports `healthDataConsent`.
- Each injury is visible to all active coaches, or only to chosen coaches (`SELECTED_COACHES`, effective immediately).
- Coaches see the ones shared with them in `GET /clients/{id}`, along with the athlete's equipment and gyms.

Gyms are open to edit by anyone:
- Every change is written to the audit log with before/after state.
- Creating a gym whose name looks like one in the same city returns `409 possible-duplicate` with `candidates`, unless `force=true`.
- Admins revert entries and merge duplicates. A merge re-points users, actual sessions and climbs, and requests for a merged gym return the target, with `requestedId`.

Actual sessions and climbs take an optional `gymId`.

Substitutions (§5) are computed from existing data:
- **Candidates:** declared variations plus visible exercises sharing a PRIMARY adaptation.
- **Equipment:** every requirement group must be met by the athlete's own equipment or the gym's (`gymId`, else their primary gym).
- **Injuries:** HIGH load on an actively injured area excludes a candidate, and MODERATE load demotes it. All injuries count, but a coach who can't see one gets the generic reason "not ideal for this athlete right now".
- **Ranking:** shared PRIMARY adaptation 3, other shared adaptation 1, declared variation bonus. Each candidate lists its reasons, and an empty result says `no-feasible-candidates`.

Performance tests (§4.12) record maxes under stated conditions (edge, grip, duration, reps):
- **Who:** the athlete and active coaches record them. The athlete, or the coach who recorded a test, changes it.
- **`PERCENT_MAX`:** in session responses it resolves to `resolved`/`resolvedDefaults`. That is the given percentage of the latest matching test's recorded load, in the same terms (added or assisted kg), with `resolvedFromTestId`. Null fields on the prescription match anything.
- **`PERCENT_BODYWEIGHT`:** resolves against the athlete's current body weight.
- **Unresolved loads** come back as `null` with a `warning`: `no-matching-test`, `bodyweight-max` or `no-body-weight`.
- **Open question:** taking the percentage of the added load, rather than of body weight plus added load, is a simplification to revisit for hangboard maxes.

Concurrency (§7.6):
- `PlanDetail`, `SessionDetail`, schedule entries and actual sessions return a `version`.
- `PATCH /plans/{id}`, `PATCH /sessions/{id}`, `POST /scheduled-sessions/{id}/move` and `PATCH /actual-sessions/{id}` accept an optional `version`. A stale one gets `409 stale-version` with `currentVersion`.
- Structure edits lock the plan row and bump its version immediately, so concurrent structure edits still conflict.

A React front end lives in [`../climb-training-web`](../climb-training-web).

Invites require a verified email. An invite without `email` returns a single-use shareable `code` (shown once). Inviting an address with no account emails it a code; once that user registers and verifies the address, the invite also appears under `GET /invites?direction=incoming`. Invites expire after 14 days.

## Configuration

| Env var | Default | Notes |
|---|---|---|
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | local `climb_training` / `climb` / `climb` | |
| `JWT_SECRET` | *(blank)* | Base64, ≥ 32 bytes. Blank = random key per start (dev only) |
| `MAIL_PROVIDER` | `logging` | `logging` writes emails to the log; `smtp` sends via `MAIL_HOST`:`MAIL_PORT` (Mailpit: `localhost:1025`) |
| `MAIL_LINK_BASE_URL` | `http://localhost:8080` | Base for links in emails |

Without Docker, set `SPRING_DOCKER_COMPOSE_ENABLED=false` when running `bootRun`.

## Layout

```
src/main/java/com/climbtraining/      application code (feature packages added per slice)
src/main/resources/application.yml    configuration
src/main/resources/db/migration/      Flyway migrations (V1__… onwards)
src/test/java/com/climbtraining/      tests
```
