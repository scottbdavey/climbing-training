# Climb Training Platform — Specification (v1)

## 1. Overview

A backend platform for climbing training. Climbers log structured workouts and follow periodized training plans; coaches build plans and prescribe sessions for their clients. A single account can be both a **climber** and a **coach**. An athlete can have **multiple coaches**, all of whom contribute to one shared schedule.

v1 is **backend/API first**: a Java/Spring REST API with a complete domain model. Client apps (mobile/web) come later and are out of scope.

### Example flow
1. Sam sets a **Goal**: "Climb V7" (needs finger strength, power, power endurance, technique).
2. Sam creates a **TrainingEvent**: "Fontainebleau trip", 12–19 April.
3. Sam invites two coaches: Alex (strength/fingers) and Jo (climbing/technique).
4. Alex builds a **TrainingPlan** for Sam targeting the goal + event: Base → Strength → Power → Peak → Deload → Trip phases.
5. Jo adds limit-bouldering sessions to Sam's schedule; Jo sees Alex's sessions exist (to avoid clashes) but not their details.
6. Sam moves Tuesday's hangboard session to Thursday (same week); Alex is notified.
7. Sam does one gym session covering both coaches' work, logs actual sets and climbing attempts, and links it to both planned sessions (API suggests them by date).
8. Sam's gym has no hangboard → API suggests substitute exercises (e.g. lifting edge) based on adaptations and available equipment.

---

## 2. Key Decisions (agreed)

| Area | Decision |
|---|---|
| Stack | Java 21, Spring Boot 4.1, Gradle 9 (wrapper), PostgreSQL 17 |
| Primary keys | `BIGINT GENERATED ALWAYS AS IDENTITY` |
| Roles | One `User`; can be CLIMBER and COACH (coach = has a `CoachProfile`) |
| Coach ↔ client | Many-to-many; started by invite + accept; either side can end |
| Coach profile | Coaches have specialities |
| Plan ownership | Plans belong to the **client**, may be created by a coach; multiple independent plans per user |
| Plan hierarchy | `TrainingPlan → TrainingPhase → TrainingWeek → PlannedSession → ExercisePrescription → PrescriptionSet` |
| Phase types | BASE, STRENGTH, POWER, POWER_ENDURANCE, PEAK, DELOAD, RECOVERY, TRIP, OTHER |
| Goals/events | Goal is standalone; plan targets an optional goal and an optional event |
| Scheduling | Separate `ScheduledSession` entity per planned session (date, status, original date) |
| Multi-coach schedule | Shared schedule; every linked coach can add sessions; athlete can move them |
| Rescheduling | Athlete may move sessions **within their TrainingWeek only**; author coach notified |
| Coach visibility | Coaches see the **whole schedule** but **only the details/results of their own sessions** |
| Exercises | Separate from prescriptions; global curated library + coach-private exercises |
| Exercise metadata | Adaptations (weighted primary/secondary), equipment requirements, variations, instructions, video links |
| Kit variants | Hybrid: separate exercises (linked as `ALTERNATIVE`) when loads aren't comparable (barbell vs dumbbell bench press, hangboard hang vs lifting-edge pick-up); otherwise one exercise whose requirement group lists the alternatives, and the prescription/log records the chosen `implement` |
| Videos | Any URL + metadata (provider, title, start/end seconds); no hosting |
| Prescriptions | Sets, reps, load, duration, rest, tempo/TUT — per set via `PrescriptionSet` |
| Actuals | `ActualSession` records what really happened; one actual can satisfy many scheduled sessions |
| Actual vs prescribed | Per-set linking; missed sets visible as gaps; extra unplanned sets allowed; substitutions record the original |
| Linking actual → planned | API auto-suggests scheduled sessions on the same local date; athlete confirms |
| Climbing | Own model: `ClimbingSession → ClimbingAttempt`, per-attempt records |
| Grades | Store original system + grade **and** a normalized numeric difficulty |
| Equipment | Users and gyms have equipment; gyms are user-contributed |
| Recommendations | v1 = exercise **substitutions** only; operate over the domain data (no separate pile of tables) |
| Plan edits | Past sessions and sessions with linked actuals are **locked** |
| Offboarding | When a relationship ends, that coach's **future** sessions are removed (history kept) |
| Auth | Spring Security built-in: email + password, JWT |
| Notifications | In-app feed via API (no email/push in v1) |
| v1 concerns | Injury tracking, timezones, GDPR export/delete, units |
| Delivery | Full domain + REST API, OpenAPI docs, integration tests |
| Email | `EmailSender` abstraction; logging + Mailpit in dev; real provider chosen later |
| Injury privacy | Visible to all active coaches by default; athlete can restrict per injury to chosen coaches |
| Busy blocks | Other coaches' sessions show **type + intensity + duration** only |
| Plan structure edits | Plan creator + owner only; other coaches add sessions into existing weeks |
| Grade normalization | Single numeric scale per discipline (boulder, route), admin-editable |
| Gym data quality | Open editing + full audit; admins merge duplicates and revert edits |
| Maxes | `PerformanceTest` entity; `PERCENT_MAX` resolves to latest matching test |
| Exercise library | Seed migration (~30–50 exercises) + admin API thereafter |

---

## 3. Technical Stack

- **Language/runtime:** Java 21
- **Framework:** Spring Boot 4.1.x (WebMVC, Validation, Data JPA, Security, Actuator)
- **Build:** Gradle 9.8 wrapper, Groovy DSL
- **Database:** PostgreSQL 17 (`compose.yaml` for local dev, alongside Mailpit)
- **Migrations:** Flyway (schema is owned by migrations; Hibernate `ddl-auto=validate`)
- **API docs:** springdoc-openapi 3.1 (`/swagger-ui.html`, `/v3/api-docs`)
- **Errors:** RFC 7807 Problem Details (`application/problem+json`)
- **Testing:** JUnit, Spring Boot Test, Testcontainers (Postgres), AssertJ. Integration tests are skipped automatically when Docker is unavailable (`@Testcontainers(disabledWithoutDocker = true)`)
- **Concurrency:** optimistic locking (`@Version`) on mutable aggregates (plans, sessions, scheduled sessions)

---

## 4. Domain Model

```
USER
 ├── CoachProfile (optional) ── specialities
 ├── Goals ── target adaptations
 ├── TrainingEvents ("Fontainebleau trip")
 ├── Equipment (personal)
 ├── Gyms used ── Gym ── GymEquipment
 ├── Injuries
 ├── Coach relationships (as coach and/or as client)
 └── TrainingPlans (owned as client)
       └── TrainingPhase (BASE, STRENGTH, POWER, PEAK, DELOAD, TRIP …)
             └── TrainingWeek
                   └── PlannedSession (authored by a coach or the athlete)
                         ├── ScheduledSession (date, status, original date)
                         └── ExercisePrescription ── Exercise
                               └── PrescriptionSet

ActualSession (what really happened)
 ├── links to 0..n ScheduledSessions
 ├── ActualExercise ── ActualSet (optionally → PrescriptionSet)
 └── ClimbingSession ── ClimbingAttempt ── Climb

EXERCISE
 ├── Adaptations (weighted)
 ├── Equipment requirements
 ├── Variations (other exercises)
 ├── Instructions
 ├── Videos (links)
 └── Body areas loaded (for injury filtering)
```

All tables have `id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY`, `created_at timestamptz`, `updated_at timestamptz`. Mutable aggregates also have `version int`. Soft-deletes use `deleted_at` only where history must be preserved (noted below).

### 4.1 Users & Coaching

**User**
- `email` (unique, case-insensitive), `password_hash`, `display_name`
- `timezone` (IANA, e.g. `Europe/London`) — required
- `unit_preference`: `METRIC | IMPERIAL` (display only; storage is SI)
- `preferred_boulder_grade_system`, `preferred_route_grade_system`
- `body_weight_kg` (optional, used for %BW loads)
- `system_role`: `USER | ADMIN`
- `status`: `ACTIVE | DELETED`

**CoachProfile** (existence = user is a coach)
- `user_id` (unique), `bio`, `accepting_clients` (bool)
- `CoachSpeciality` (lookup: FINGER_STRENGTH, STRENGTH_CONDITIONING, BOULDERING, SPORT, TRAD, COMPETITION, INJURY_REHAB, MOBILITY, YOUTH, …) via `coach_profile_speciality` join

**CoachInvite**
- `inviter_user_id`, `direction`: `COACH_TO_CLIENT | CLIENT_TO_COACH`
- `invitee_user_id` (if inviting an existing user by email) **or** `invite_code` (shareable, single-use)
- `status`: `PENDING | ACCEPTED | DECLINED | REVOKED | EXPIRED`, `expires_at` (default 14 days)

**CoachClient** (the relationship)
- `coach_user_id`, `client_user_id`
- `status`: `ACTIVE | ENDED`, `started_at`, `ended_at`, `ended_by_user_id`
- Unique partial index: one `ACTIVE` row per (coach, client)
- Re-linking after ending creates a new row (history preserved)
- **Self-coaching is not a relationship**: a user can always build their own plans as an athlete; `coach_user_id ≠ client_user_id` enforced.

### 4.2 Goals & Events

**Goal**
- `user_id`, `title` ("Climb V7"), `description`
- `discipline`: `BOULDER | SPORT | TRAD | ALPINE | OTHER` (optional)
- `target_grade_id` (optional), `target_date` (optional)
- `status`: `ACTIVE | ACHIEVED | ABANDONED`
- `GoalAdaptation`: (`goal_id`, `adaptation_id`, `priority` 1–3) — e.g. finger strength (1), power (1), power endurance (2), technique (2)

**TrainingEvent**
- `user_id`, `name` ("Fontainebleau"), `type`: `TRIP | COMPETITION | PROJECT_SEASON | OTHER`
- `location`, `start_date`, `end_date` (local dates)

### 4.3 Training Plans

**TrainingPlan**
- `owner_user_id` (the client — always), `created_by_user_id` (coach or self)
- `name`, `description`, `goal_id?`, `event_id?`
- `start_date`, `end_date` (derived from weeks or explicit)
- `status`: `DRAFT | ACTIVE | COMPLETED | ARCHIVED`
- Multiple plans per user may overlap in time.

**TrainingPhase**
- `plan_id`, `type` (enum above), `name`, `sequence`, `notes`
- Optional `focus_adaptations` (weighted, reuse adaptation link pattern)

**TrainingWeek**
- `phase_id`, `week_number` (within plan), `start_date` (local date; week = 7 days from start)
- `intent` (e.g. "deload", "test week"), `notes`
- Weeks within a plan must not overlap.

**PlannedSession**
- `week_id`, `author_user_id` (coach or the athlete), `title`, `session_type`: `HANGBOARD | LIMIT_BOULDERING | POWER | POWER_ENDURANCE | ENDURANCE_ARC | STRENGTH | MOBILITY | ROUTE_VOLUME | OUTDOOR | TRIP_DAY | REST | OTHER`
- `planned_day_offset` (0–6 within week), `estimated_duration_min`, `intensity` (1–10), `coach_notes`
- `status`: `ACTIVE | CANCELLED` (+ `cancel_reason`: `COACH_REMOVED | DELETED_BY_AUTHOR | …`) — soft-cancel to preserve history

**ExercisePrescription**
- `planned_session_id`, `exercise_id`, `sequence`, `notes`
- `implement_equipment_id?` — which of the exercise's alternative equipment to use (e.g. RINGS for pull-ups); must belong to one of the exercise's requirement groups. Null = athlete's choice.
- Defaults applied to sets unless overridden: `sets`, `reps`, `load_type`, `load_value`, `duration_s`, `rest_between_reps_s`, `rest_between_sets_s`, `tempo` (e.g. `"3-1-1-0"`), `tut_s`, `edge_mm`, `grip_type`, `target_rpe`, `target_grade_id`

**PrescriptionSet** (one row per prescribed set; supports pyramids/drop sets)
- `prescription_id`, `set_number`, `reps`, `load_type`, `load_value`, `duration_s`, `rest_after_s`, `tempo`, `tut_s`, `edge_mm`, `grip_type`, `target_rpe`

**Load types:** `BODYWEIGHT | ADDED_KG | ASSISTED_KG | PERCENT_BODYWEIGHT | PERCENT_MAX | RPE`
**Grip types:** `HALF_CRIMP | FULL_CRIMP | OPEN_HAND | THREE_FINGER_DRAG | PINCH | SLOPER | MIXED`

### 4.4 Scheduling

**ScheduledSession** (1:1 with PlannedSession in v1; designed to allow repeats later)
- `planned_session_id` (unique), `athlete_user_id` (denormalized for calendar queries)
- `scheduled_date` (local date), `scheduled_time?` (local time), `timezone` (athlete's zone at scheduling time)
- `original_date` (first scheduled date — kept for audit), `moved_by_user_id?`, `moved_at?`
- `status`: `SCHEDULED | COMPLETED | PARTIAL | SKIPPED | CANCELLED`
- Created automatically when a PlannedSession is created (date = week start + day offset).

**Rescheduling rules**
- **Athlete** may move any of their scheduled sessions to another date **within the same TrainingWeek**. Moving outside the week → `422` with problem type `reschedule-outside-week`.
- **Author coach** may move their own sessions anywhere within the plan's weeks (moving to another week re-parents the PlannedSession to that week).
- Every move by the athlete creates a notification for the author coach.
- Locked sessions (see §6.2) cannot be moved.

### 4.5 Actual Sessions (what really happened)

**ActualSession**
- `athlete_user_id`, `local_date`, `started_at` (timestamptz), `ended_at?`, `timezone`
- `location_type`: `GYM | HOME | CRAG | OTHER`, `gym_id?`, `location_text?`
- `session_rpe` (1–10), `notes`, `felt` (1–5 optional)

**ActualSessionLink** (many-to-many: one actual satisfies many scheduled sessions)
- `actual_session_id`, `scheduled_session_id`, `linked_at`
- A scheduled session may be linked to at most one actual session.

**ActualExercise**
- `actual_session_id`, `exercise_id`, `sequence`
- `prescription_id?` (the prescription it fulfils)
- `substituted_for_exercise_id?` (if the athlete swapped the prescribed exercise)
- `implement_equipment_id?` — the equipment actually used (same rule as the prescription). Using a different implement than prescribed is not a substitution.
- `notes`

**ActualSet**
- `actual_exercise_id`, `set_number`, `prescription_set_id?` (null = extra, unplanned set)
- `reps`, `load_type`, `load_value`, `duration_s`, `rest_after_s`, `tempo`, `tut_s`, `edge_mm`, `grip_type`, `rpe`
- `completed` (bool), `failure_note?`

**Compliance (derived, not stored)**
- For each linked scheduled session: prescribed sets vs matched actual sets → `COMPLETED` (all matched), `PARTIAL` (some), else unchanged.
- Response includes per-set diff: prescribed vs actual values, missing sets, extra sets, substitutions.
- `ScheduledSession.status` is updated when links change; the athlete can explicitly mark `SKIPPED`.

### 4.6 Climbing

**Climb** (user-owned, reusable across sessions to track projects)
- `user_id`, `name?`, `discipline`: `BOULDER | SPORT | TRAD | TOP_ROPE | BOARD`
- `grade_id` (as given), `gym_id?`, `crag_text?`, `board_type?` (`MOONBOARD | KILTER | TENSION | OTHER`), `board_angle_deg?`
- `is_project` (bool), `sent_at?`

**ClimbingSession**
- `actual_session_id` (unique), `discipline_focus`, `notes`

**ClimbingAttempt** (one row per attempt)
- `climbing_session_id`, `climb_id`, `attempt_number` (within session)
- `style`: `ONSIGHT | FLASH | REDPOINT | REPEAT | WORKING`
- `result`: `SEND | FALL | HIGHPOINT | DOGGED | TOP_ROPE_CLEAN`
- `highpoint_pct?` (0–100), `rest_before_s?`, `rpe?`, `notes`
- Sending a climb sets `Climb.sent_at` if not already set.

### 4.7 Grades

**GradeSystem** (seed data): `V`, `FONT`, `YDS`, `FRENCH`, `UIAA`, `EWBANK`, `BRITISH_TECH`, `GYM_CIRCUIT`
**Grade**
- `grade_system_id`, `label` ("7A", "V6", "6c+"), `sort_order`
- `normalized_difficulty` (numeric) — per discipline (boulder vs route scales are separate)

**Gym circuits:** `GymCircuitGrade` (`gym_id`, `colour`, `min_normalized`, `max_normalized`); attempts on circuit grades use the midpoint for analytics.

All climbing records store the **grade as entered** (FK to `Grade`) and analytics use `normalized_difficulty`. The conversion table is seeded via migration and admin-editable.

**Normalization scales** (two separate scales; never compared across disciplines):
- **Boulder scale:** V-grade number is the anchor — `VB = -1`, `V0 = 0` … `V17 = 17`. Font grades map onto it (e.g. `6A = 3`, `6B+ = 4.5`, `7A = 6`, `7A+ = 7`, `8A = 11`); half-steps allowed for Font grades between V-grades.
- **Route scale:** French sub-grade index is the anchor — one point per step including `+`: `5a = 10`, `5a+ = 11` … `6a = 16`, `7a = 22`, `8a = 28`, `9a = 34`, `9c = 38`. YDS, UIAA, Ewbank and British map onto it.
- Based on commonly published comparison charts (Rockfax / theCrag style). Values live in the `grade` table — changing them is an admin data edit, not a code change.
- Display conversion picks the grade in the target system with the closest `normalized_difficulty` (ties → lower grade).

### 4.8 Exercises

**Exercise**
- `name`, `slug`, `description`, `category`: `FINGER | STRENGTH | POWER | ENDURANCE | MOBILITY | TECHNIQUE | ANTAGONIST | CORE | WARMUP`
- `visibility`: `GLOBAL | PRIVATE`, `owner_user_id?` (null for GLOBAL; coach for PRIVATE)
- `default_metrics`: which fields are relevant (e.g. hangboard → duration, edge, load, grip)
- `deleted_at` (soft delete — referenced by history)

**Adaptation** (lookup): `FINGER_STRENGTH`, `POWER`, `POWER_ENDURANCE`, `ENDURANCE`, `STRENGTH`, `TECHNIQUE`, `MOBILITY`, `CORE`, `ANTAGONIST`, …
**ExerciseAdaptation**: (`exercise_id`, `adaptation_id`, `emphasis`: `PRIMARY | SECONDARY`)

**Equipment** (global lookup): `HANGBOARD`, `LIFTING_EDGE`, `CAMPUS_BOARD`, `SPRAY_WALL`, `SYSTEM_BOARD`, `MOONBOARD`, `KILTER`, `PULL_UP_BAR`, `RINGS`, `BARBELL`, `DUMBBELLS`, `KETTLEBELL`, `WEIGHT_VEST`, `PULLEY`, `BOULDER_WALL`, `LEAD_WALL`, …
**ExerciseEquipmentRequirement**: (`exercise_id`, `equipment_id`, `requirement_group`)
- Within a group = alternatives (OR); across groups = all required (AND). E.g. weighted hang: group 1 = {HANGBOARD, LIFTING_EDGE}, group 2 = {DUMBBELLS, WEIGHT_VEST, PULLEY}.

**ExerciseVariation**: (`exercise_id`, `variation_exercise_id`, `relation`: `EASIER | HARDER | ALTERNATIVE`)
**ExerciseInstruction**: (`exercise_id`, `step_number`, `text`, `cue?`, `safety_note?`)
**ExerciseVideo**: (`exercise_id`, `url`, `provider`: `YOUTUBE | VIMEO | INSTAGRAM | OTHER`, `title`, `start_s?`, `end_s?`, `added_by_user_id`)
- URL must be `https`; provider detected from host; no embedding/hosting in v1.

**ExerciseBodyArea** (for injury filtering): (`exercise_id`, `body_area`, `load_level`: `LOW | MODERATE | HIGH`)

**Global library curation**
- A starter library of about 30–50 exercises ships as a repeatable Flyway seed migration, with adaptations, equipment, body areas, instructions and at least one video each where available. It covers hangboard protocols, limit bouldering, campus, board climbing, ARC/endurance, 4x4s, pull/push strength, antagonists, core, mobility and warm-ups.
- After launch, admins maintain GLOBAL exercises through the API (`POST/PATCH/DELETE /exercises` with `ADMIN` role). Seed migrations only insert rows that are missing (matched on `slug`), so admin edits are never overwritten.
- Promoting coach-private exercises to global is out of scope for v1.

### 4.9 Equipment & Gyms

**Gym** (user-contributed): `name`, `city`, `country`, `created_by_user_id`, `merged_into_gym_id?`
**GymEquipment**: (`gym_id`, `equipment_id`, `notes?`, `added_by_user_id`)
**UserGym**: (`user_id`, `gym_id`, `is_primary`)
**UserEquipment**: (`user_id`, `equipment_id`, `location`: `HOME | PORTABLE`, `notes?`)

**Data quality: open editing + audit + admin fix (no approval queue)**
- Any user can create a gym and add or remove its equipment and circuit grades.
- **GymAuditLog**: (`gym_id`, `actor_user_id`, `action`: `CREATED | UPDATED | EQUIPMENT_ADDED | EQUIPMENT_REMOVED | CIRCUIT_UPDATED | MERGED | REVERTED`, `before` jsonb, `after` jsonb, `created_at`) — written for every change.
- Search-before-create: `POST /gyms` returns `409 possible-duplicate` with candidates when a gym with a similar name exists in the same city, unless `?force=true`.
- **Admin merge:** `POST /admin/gyms/{id}/merge-into/{targetId}` re-points `UserGym`, `ActualSession.gym_id`, `Climb.gym_id` and circuit grades to the target, unions equipment, and sets `merged_into_gym_id`. Requests for a merged gym return the target.
- **Admin revert:** `POST /admin/gyms/{id}/audit/{entryId}/revert` applies the entry's `before` state (itself audited).
- Users removed from history are shown as "Former user" in the audit log.

### 4.10 Injuries

**Injury**
- `user_id`, `body_area`: `FINGER_A2 | FINGER_A4 | FINGER_OTHER | WRIST | ELBOW | SHOULDER | NECK | BACK | KNEE | ANKLE | HIP | OTHER`
- `side`: `LEFT | RIGHT | BOTH | NA`, `severity` 1–5, `status`: `ACTIVE | RECOVERING | RESOLVED`
- `onset_date`, `resolved_date?`, `notes`
- `visibility`: `ALL_COACHES | SELECTED_COACHES` (default `ALL_COACHES`)

**InjuryCoachAccess**: (`injury_id`, `coach_user_id`) — used when `visibility = SELECTED_COACHES`; lists the coaches allowed to see it.

- A hidden injury is invisible to excluded coaches: it is left out of lists, exports to them and notifications.
- Hidden injuries **still** filter substitutions for every caller (safety first). For a coach who can't see the injury, the reason is generic (`"not suitable for this athlete right now"`), so the injury isn't revealed.
- A coach added later gets access only if visibility is `ALL_COACHES`.

### 4.12 Performance Tests (maxes)

**PerformanceTest**
- `athlete_user_id`, `exercise_id`, `tested_on` (local date), `recorded_by_user_id` (athlete or coach)
- Conditions: `edge_mm?`, `grip_type?`, `duration_s?` (e.g. a 10 s max hang), `reps?` (1RM = 1)
- Result: `load_type` (`ADDED_KG | ASSISTED_KG | BODYWEIGHT`), `load_value`, `body_weight_kg_at_test?`
- `notes`, optional `actual_session_id` (if done within a logged session)

**Resolving `PERCENT_MAX`:** pick the athlete's latest test for the same exercise with matching conditions (edge_mm, grip_type, duration_s, reps — nulls on the prescription act as wildcards). The response includes the resolved absolute load and the test it came from (`resolvedFromTestId`). If no test matches, absolute load is `null` with warning `no-matching-test`.

**Permissions:** the athlete can read and write all their tests. Any active coach can read them and record new tests for the athlete.

### 4.11 Notifications

**Notification**
- `recipient_user_id`, `type`, `payload` (jsonb), `read_at?`, `created_at`
- Types: `INVITE_RECEIVED`, `INVITE_ACCEPTED`, `INVITE_DECLINED`, `RELATIONSHIP_ENDED`, `SESSION_ADDED` (coach added a session to athlete's schedule), `SESSION_MOVED` (athlete moved a coach's session), `SESSION_COMPLETED` (actual linked to coach's session), `SESSIONS_REMOVED` (future sessions removed on offboarding)
- Created via Spring application events (`@TransactionalEventListener(AFTER_COMMIT)`) so delivery channels can be added later.

---

## 5. Recommendations (v1: Exercise Substitutions)

Implemented as a service querying existing tables — no dedicated recommendation tables.

`GET /api/v1/exercises/{id}/substitutions?athleteId=&gymId=`

Algorithm:
1. **Candidates:** the exercise's declared variations (`ALTERNATIVE`, then `EASIER`/`HARDER`) plus visible exercises sharing at least one `PRIMARY` adaptation.
2. **Equipment filter:** keep candidates whose every requirement group is satisfied by `UserEquipment ∪ GymEquipment(gymId or athlete's primary gym)`.
3. **Injury filter:** exclude candidates with `HIGH` load on a body area with an `ACTIVE` injury; demote `MODERATE`. This uses **all** of the athlete's injuries, including ones hidden from the requesting coach; in that case the reason is generic (see §4.10).
4. **Visibility:** global + private exercises owned by the requesting coach (or by any of the athlete's active coaches if the athlete requests).
5. **Rank:** adaptation overlap score (PRIMARY match = 3, SECONDARY = 1), +bonus for declared variation, −penalty for injury demotion.
6. Return top N with reasons (`"matches PRIMARY FINGER_STRENGTH"`, `"requires LIFTING_EDGE (available at home)"`).

Data is shaped so later features (goal → adaptations → suggested exercises, load progression, overload warnings) can reuse the same queries.

---

## 6. Business Rules & Permissions

### 6.1 Access matrix

| Resource | Athlete (owner) | Active coach of athlete | Other users |
|---|---|---|---|
| Profile, goals, events | Read/write | Read | — |
| Injuries | Read/write; set per-injury coach visibility | Read those visible to them (§4.10) | — |
| Performance tests | Read/write | Read; record new | — |
| Equipment, gyms used | Read/write | Read | — |
| Training plans (structure) | Read/write all | Read all plans' phase/week skeleton; write plans they created | — |
| PlannedSession — own-authored | Move within week; cancel; cannot edit coach's prescription | Full read/write | — |
| PlannedSession — other coach's | Read | **Busy block only**: date, time, session type, intensity, duration (no title, notes, author detail or prescriptions) | — |
| ScheduledSession | Read/move (within week) / skip | Read (details per above) | — |
| ActualSession + sets + attempts | Read/write | Read **only** the parts linked to their sessions (linked actual exercises/sets, compliance); unlinked actuals appear as busy blocks (date, type, duration, RPE) | — |
| Climbs / attempts | Read/write | Read if part of a linked actual session | — |
| Exercises GLOBAL | Read | Read | Read; ADMIN writes |
| Exercises PRIVATE | Read if used in their prescriptions | Owner writes; other coaches of same athlete read when referenced | — |
| Notifications | Own only | Own only | — |

- Coaches may add PlannedSessions to **any** of an active client's plans, provided they are a coach of that client. Only the author (or the athlete, for cancel/move) can change a session.
- Phase/week structure of a plan is editable **only** by the plan's creator and the owner athlete. Other coaches add sessions into existing weeks, or create their own plan for the athlete. Attempts by other coaches return `403` (they can see the plan, so `404` would mislead).
- Authorization is enforced in the service layer via a `PermissionService` (plus Spring method security), never by ID obscurity. Sequential BIGINT IDs are therefore safe but must always be checked — every endpoint has a 403/404 test.
- Unauthorized access to an existing resource returns `404` (avoid leaking existence).

### 6.2 Locking

A PlannedSession (and its prescriptions/sets) is **locked** when:
- its ScheduledSession date is before "today" in the athlete's timezone, **or**
- it has an `ActualSessionLink`.

Locked sessions cannot be edited, moved, or deleted (→ `409` `session-locked`). Phases/weeks containing locked sessions cannot be deleted; they can be renamed/annotated. Unlinking an actual unlocks a future session.

### 6.3 Offboarding (relationship ends)

When a `CoachClient` becomes `ENDED` (by either party):
1. All of that coach's PlannedSessions in the client's plans that are **unlocked and dated today or later** are set `CANCELLED` with `cancel_reason = COACH_REMOVED`; their ScheduledSessions become `CANCELLED`.
2. Past/locked sessions remain as history, attributed to the coach.
3. Plans created by the coach remain owned by the client; `created_by_user_id` retained for attribution.
4. Coach immediately loses all read access to the client.
5. Notifications: client gets `SESSIONS_REMOVED` (with count); the other party gets `RELATIONSHIP_ENDED`.
6. Private exercises of the coach referenced by retained history remain readable to the client in that history context.

### 6.4 Linking actuals

- `GET /api/v1/actual-sessions/{id}/suggested-links` returns the athlete's `SCHEDULED`/`PARTIAL` scheduled sessions on the same `local_date` (and, ranked lower, ±1 day within the same week), each with an exercise-match score.
- Athlete confirms with `POST /api/v1/actual-sessions/{id}/links`.
- Per-set linking (`ActualSet.prescription_set_id`) must reference a prescription set of a linked scheduled session — validated.
- Logging is allowed without any link (unplanned sessions).

---

## 7. Cross-cutting Concerns

### 7.1 Timezones
- Calendar concepts (`scheduled_date`, `local_date`, week `start_date`) are `LocalDate` in the **athlete's** timezone; instants (`started_at`, `created_at`) are `timestamptz` UTC.
- "Today" for locking/offboarding uses the athlete's timezone, not the coach's or server's.
- Coaches see dates as the athlete's local dates (API returns `timezone` alongside).
- If an athlete changes timezone, existing scheduled dates are **not** shifted.

### 7.2 Units
- Storage is canonical SI: load in **kg** (`numeric(6,2)`), durations in **seconds**, edge size in **mm**, body weight in kg.
- API accepts and returns canonical units; an optional `?units=imperial` (or `Accept-Units` header) converts weights to lb for display. Edge size always mm.
- Percent loads (%BW, %max) stored as percentages, resolved at read time using body weight / recorded max when available.

### 7.3 GDPR
- `GET /api/v1/me/export` → JSON archive (async job if large) of all data the user owns or authored.
- `DELETE /api/v1/me` (with password confirmation):
  - **As athlete:** hard-delete plans, schedules, actuals, climbs, goals, events, injuries, equipment, notifications.
  - **As coach:** all relationships ended (offboarding rules apply); sessions authored in clients' retained history are kept but author anonymised ("Former coach"); private exercises referenced by others are retained with owner nulled and visibility restricted to referencing users; unreferenced private exercises deleted.
  - User row: PII scrubbed (email, name, hash), status `DELETED`.
- Injuries are health data (GDPR special category): explicit consent flag on first injury entry; included in export; excluded from logs.

### 7.4 Security
- Passwords hashed with Argon2id (or BCrypt cost ≥ 12).
- JWT access tokens (15 min) + rotating refresh tokens (30 days) stored hashed in `refresh_token` table; reuse detection revokes the token family.
- Login rate limiting / lockout after repeated failures.
- CORS configurable; HTTPS assumed at the edge.

### 7.5 Email
- `EmailSender` port interface (`send(EmailMessage)`; named to avoid clashing with Spring's `MailSender`) with templates for: email verification, password reset, invite for someone without an account, invite received.
- Adapters:
  - `LoggingEmailSender` (default for tests): writes the email to the log.
  - `SmtpEmailSender` pointed at **Mailpit** in the devcontainer (web UI to inspect sent mail).
  - A production provider (SES or Postmark) is chosen later and only needs a new adapter. No provider secrets in this repo.
- Selected by `app.mail.provider=logging|smtp`.
- Flows supported end to end in v1:
  - **Email verification** on register (single-use token valid for 24 h). Unverified users can log in but cannot send invites.
  - **Password reset** (single-use token valid for 1 h, stored hashed). The response is always `202`, so it doesn't reveal whether the email exists.
  - **Invite to a non-user**: the email contains the invite code. Registering with that email automatically surfaces the pending invite.
- Sending is triggered after commit (`@TransactionalEventListener`). A failure is logged and retried (3 attempts), and never rolls back the business transaction.

### 7.6 Concurrency
- Optimistic locking on `TrainingPlan`, `PlannedSession`, `ScheduledSession`; stale writes → `409` `stale-version` with current version.
- Two coaches adding sessions on the same day is allowed (no blocking); the shared calendar shows both.

---

## 8. REST API (v1)

Base path `/api/v1`. JSON. Paginated lists use `?page=&size=` and return `{items, page, size, total}`.

**Auth**
- `POST /auth/register`, `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout`
- `POST /auth/verify-email`, `POST /auth/resend-verification`
- `POST /auth/password-reset/request`, `POST /auth/password-reset/confirm`

**Me / profile**
- `GET|PATCH /me`, `GET /me/export`, `DELETE /me`
- `PUT|DELETE /me/coach-profile`, `GET /coach-specialities`
- `GET|POST|DELETE /me/equipment`, `GET|POST|DELETE /me/gyms`
- `GET|POST|PATCH|DELETE /me/injuries[/{id}]`, `PUT /me/injuries/{id}/visibility` `{visibility, coachIds[]}`
- `GET|POST /athletes/{athleteId}/performance-tests`, `PATCH|DELETE /performance-tests/{id}`
- `GET|POST|PATCH|DELETE /me/goals[/{id}]`, `GET|POST|PATCH|DELETE /me/events[/{id}]`
- `GET /me/notifications`, `POST /me/notifications/{id}/read`, `POST /me/notifications/read-all`

**Coaching**
- `POST /invites` (by user email or generate code), `GET /invites?direction=incoming|outgoing`
- `POST /invites/{id}/accept|decline|revoke`, `POST /invites/redeem` (code)
- `GET /me/coaches`, `GET /me/clients`, `POST /relationships/{id}/end`
- `GET /clients/{athleteId}` (coach view: profile, goals, events, injuries, equipment)

**Plans** (athlete path for self, coach uses `athleteId`)
- `GET|POST /athletes/{athleteId}/plans`, `GET|PATCH|DELETE /plans/{planId}`
- `POST /plans/{planId}/phases`, `PATCH|DELETE /phases/{id}`, `POST /phases/{id}/reorder`
- `POST /phases/{phaseId}/weeks`, `PATCH|DELETE /weeks/{id}`
- `POST /weeks/{weekId}/sessions`, `GET|PATCH|DELETE /sessions/{id}`
- `POST /sessions/{id}/prescriptions`, `PATCH|DELETE /prescriptions/{id}`
- `PUT /prescriptions/{id}/sets` (replace set list)

**Schedule**
- `GET /athletes/{athleteId}/schedule?from=&to=` — calendar of scheduled sessions (detail level per §6.1)
- `POST /scheduled-sessions/{id}/move` `{date, time?}`
- `POST /scheduled-sessions/{id}/skip`

**Actuals & climbing**
- `GET|POST /athletes/{athleteId}/actual-sessions`, `GET|PATCH|DELETE /actual-sessions/{id}`
- `GET /actual-sessions/{id}/suggested-links`, `POST|DELETE /actual-sessions/{id}/links[/{scheduledSessionId}]`
- `POST /actual-sessions/{id}/exercises`, `PATCH|DELETE /actual-exercises/{id}`, `PUT /actual-exercises/{id}/sets`
- `PUT /actual-sessions/{id}/climbing` (create/update climbing session), `POST /climbing-sessions/{id}/attempts`, `PATCH|DELETE /attempts/{id}`
- `GET|POST|PATCH /me/climbs[/{id}]`
- `GET /scheduled-sessions/{id}/compliance` — prescribed vs actual diff

**Exercises & reference data**
- `GET /exercises?adaptation=&equipment=&category=&q=`, `GET /exercises/{id}`
- `POST /exercises` (coach → PRIVATE; admin → GLOBAL), `PATCH|DELETE /exercises/{id}`
- `POST|DELETE /exercises/{id}/videos[/{videoId}]`, `PUT /exercises/{id}/instructions`, `PUT /exercises/{id}/adaptations`, `PUT /exercises/{id}/equipment`, `PUT /exercises/{id}/variations`, `PUT /exercises/{id}/body-areas`
- `GET /exercises/{id}/substitutions?athleteId=&gymId=`
- `GET /adaptations`, `GET /equipment`, `GET /grade-systems`, `GET /grade-systems/{id}/grades`
- `GET|POST /gyms?q=`, `GET|PATCH /gyms/{id}`, `POST|DELETE /gyms/{id}/equipment`, `PUT /gyms/{id}/circuit-grades`, `GET /gyms/{id}/audit`

**Admin** (`ADMIN` role)
- `POST /admin/gyms/{id}/merge-into/{targetId}`, `POST /admin/gyms/{id}/audit/{entryId}/revert`
- `PUT /admin/grade-systems/{id}/grades` (edit normalization values)
- GLOBAL exercise create/update/delete via the `/exercises` endpoints

---

## 9. Edge Cases

| Scenario | Expected behaviour |
|---|---|
| Athlete moves session to a date in the next week | `422 reschedule-outside-week` |
| Athlete moves a past or completed session | `409 session-locked` |
| Coach edits a prescription already logged against | `409 session-locked` |
| Two coaches edit same plan structure concurrently | Second write `409 stale-version` |
| Coach adds a session to a week in the past | Rejected (`422 date-in-past`) |
| One actual satisfies 2 coaches' sessions | Two `ActualSessionLink` rows; each coach sees only their own linked exercises + compliance |
| Athlete logs an extra set not prescribed | `ActualSet.prescription_set_id = null`, shown as "extra" |
| Athlete swaps hangboard for lifting edge | `ActualExercise.exercise_id = lifting edge`, `substituted_for_exercise_id = hangboard`; prescription still counted as fulfilled (marked substituted) |
| Athlete does fewer sets than prescribed | Compliance shows missing sets; status `PARTIAL` |
| Relationship ended mid-week | Coach's future (today onwards, unlocked) sessions cancelled; today's already-logged session kept |
| Coach re-invited after ending | New `CoachClient` row; previously cancelled sessions are not restored |
| Invite to someone already coaching you | `409 relationship-exists` |
| User invites themselves | `422` |
| Coach deletes a private exercise used in history | Soft-deleted; still resolvable in history, hidden from search/new prescriptions |
| Climb graded in Font, user prefers V | Stored as Font; response includes normalized difficulty and a converted display label in preferred system |
| Gym circuit colour grade | Normalized via gym's circuit range midpoint |
| %BW load with no body weight recorded | Stored as percentage; absolute load returned as `null` with warning |
| Athlete changes timezone | Existing dates unchanged; new "today" calculations use new zone |
| Overlapping plans from different coaches | Allowed; schedule merges all plans' sessions |
| Session logged at 23:30 crossing midnight | `local_date` = date session started in athlete's tz |
| Account deleted while coaching others | Offboarding applied to every client; authored history anonymised |
| Week deleted that contains locked sessions | `409` |
| Substitution with no equipment-feasible candidates | Empty list with reason `no-feasible-candidates` |
| Injury hidden from Coach A; Coach A asks for substitutions | Unsafe exercises still excluded; reason is generic |
| Athlete switches an injury from ALL to SELECTED coaches | Excluded coaches lose access immediately |
| Coach B tries to add a phase to Coach A's plan | `403 plan-structure-forbidden` |
| `PERCENT_MAX` prescription, no matching test | Absolute load `null`, warning `no-matching-test` |
| New performance test recorded | Future resolutions use it; past actuals keep the values that were logged |
| Two users create "The Castle" in London | Second gets `409 possible-duplicate` unless forced; admin can merge later |
| Gym merged while a user has it as primary | `UserGym` re-pointed to the target; primary flag kept |
| Password reset for unknown email | `202`, no email sent |
| Unverified user tries to invite | `403 email-not-verified` |
| Mail delivery fails | Business action succeeds; mail retried 3× and logged |

---

## 10. Testing Strategy

- **Integration tests** (Testcontainers Postgres) for every endpoint, including Flyway migrations from scratch.
- **Permission matrix tests:** for each resource, verify owner / active coach / other coach of same athlete / ended coach / stranger / admin.
- **Domain rule tests:** rescheduling bounds, locking, offboarding, compliance diff, substitutions ranking, grade normalization, unit conversion, timezone "today".
- **Security tests:** token expiry, refresh rotation + reuse detection, password hashing, rate limiting.
- Seed data fixture: sample global exercise library, adaptations, equipment, grade tables.
- Commands: `./gradlew build`, `./gradlew test`.

---

## 11. Out of Scope (v1)

- Mobile/web clients and offline sync
- Production email provider (abstraction + Mailpit only), push notifications
- Promoting coach-private exercises to the global library
- Gym edit approval queue
- Video upload/hosting
- Load progression suggestions, overload/conflict warnings, goal → exercise suggestions (data model supports them)
- Payments/billing for coaches, coach directory/marketplace
- Coach organisations/teams/gyms as tenants
- Recurring session templates
- Social features (sharing, feeds)
- Integrations (Moonboard/Kilter apps, wearables, Tindeq/force gauges)

---

## 12. Open Questions

All questions from the initial interview are resolved; the decisions are listed in §2. Remaining items to decide before production:

1. Production email provider (SES vs Postmark) and sending domain.
2. Hosting and deployment target.
