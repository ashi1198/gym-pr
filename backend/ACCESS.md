# Access and storage

## Authentication

Register with a unique normalized email and a password of at least 12 non-padding characters and at most 72 UTF-8 bytes. Login preserves compatibility with existing shorter passwords. A login returns a 30-minute bearer and a single-use refresh token within a seven-day session. POST /auth/refresh rotates the refresh token. POST /auth/logout and /auth/logout-all revoke sessions. Requests check the database for the session and current role. AUTH_ATTEMPTS limits login, registration and refresh per client IP in each process over 15 minutes. Configure trusted ingress and shared limits before scaling. Browser origins require explicit CORS_ORIGINS entries.

The Android build requires GYMPR_API_URL to be an HTTPS origin ending with / with no user information, explicit port, query or fragment. A missing origin blocks release builds. The debug app shows a configuration message when no origin is set. Redirects and cleartext are disabled. Request logs omit bodies, URLs, credentials and headers. The manifest and backup rules exclude app data. The app holds credentials in process memory and removes the legacy preference. A revoked session returns to login. Offline logout clears local access even if remote revocation fails.

## Local account data

Workout, reminder, diet profile, food and water keys in DataStore include the authenticated account ID. Logout replaces the navigation stack and clears visible notifications. No legacy unscoped entry can be attributed safely to a user, so those keys remain unread and are never automatically assigned. Existing account-specific entries remain available on subsequent login until app data is cleared. Workouts retain up to 500 entries, food up to 1,000, and water up to 60 dates. These logs are device-local. No cloud sync or cross-device merge is implied. Network reads can be retried after reconnect. The app does not queue server writes for replay. Alarms only display for the active account. Process death and reboot require a new login to reactivate reminders.

## Authorization

| Resource | Rule |
| --- | --- |
| Gym discovery | Public summaries, active member count and published plans. Owner IDs, private records and proof locations are omitted. |
| Ranking | Authenticated global ranking. A gym board requires its owner or an active member. Highest result per athlete, 1–50 rows. Other athletes use position labels, which cannot prevent inference in small groups. |
| PR history | The signed-in athlete only. New PRs must exceed that athlete's previous best even across gyms. A gym requires current membership or ownership. Solo PRs are allowed. |
| Gym operations | Only the owning account can manage plans, join decisions, member rosters, visit reports and review other athletes’ proof at that gym. |
| Booking | The booking holder can list and cancel. Foreign IDs return 404. The gym owner sets hourly capacity from 0 to 1,000. Zero pauses new reservations. |

Bookings start on a whole UTC hour within 90 days. The full hour must fit within active membership. All session types share capacity. Concurrent attempts serialize on the gym row, repeat requests return the existing booking and repeat cancellations are safe. Lowering capacity preserves existing bookings.

## Attendance and discovery

A QR payload identifies a gym. A static QR cannot establish presence. Direct and scanned check-ins use POST /attendance/check-in and the authenticated member ID. Membership starts inclusively and ends exclusively. Ownership alone confers no attendance rights. Concurrent scans lock the membership row and a unique constraint permits one visit per member, gym and gym-local calendar date. Repeats return the original visit. Gym creation accepts an IANA timeZone, default UTC. Historical timestamps are interpreted as UTC. Owner reports accept today=true for that gym. Streaks count distinct local dates and use the most recent gym’s day as today.

GET /gyms takes a literal search term, limit (1–100, default 50), and after (the previous X-Next-Cursor value). Keep filters unchanged. Text order is name then ID. Nearby requests require lat and lng and optionally radiusKm (positive, up to 500, default 15). Distance filtering and distance/ID ordering occur in PostgreSQL before pagination. The response remains an array.

## Proof review

POST /uploads/pr-video accepts an authenticated raw video/mp4 body up to 16 MiB and 60 seconds. MP4 metadata is validated. The server stores private bytes in PostgreSQL and returns an opaque ID. Attach it once via proofId on POST /pr-records within 24 hours. Subsequent uploads prune expired unassociated clips. Attached clips remain until explicitly removed under a retention policy. No user-supplied external video URLs are accepted. The legacy sentinel none is accepted.

Only the author and associated gym owner can fetch GET /uploads/record/:id. The owner reads a 25-item pending queue at GET /uploads/gym/:gymId and PATCHes /uploads/record/:id with APPROVED or REJECTED status once. Self-review is disallowed. Solo and self-owned gym evidence has no independent reviewer. The evidence status describes the video only. Rankings are self-reported and are not certified. Before production, review consent, quotas, isolated media inspection, retention, deletion and access auditing.

## Billing

Currency is INR. Plan prices, membership fees and payment amounts persist in integer paise. Existing display fields expose rupee values. IDs bind orders to plans and frozen durations. Only NODE_ENV=test permits POST /payments/initiate. Neither members nor owners can confirm a payment over HTTP. The test harness submits provider-neutral paid, failed and refunded events to the internal reconciliation function. It checks currency, amount, order, plan, event identity and membership before changing dates. A refund of a superseded extension requires manual reconciliation. There is no live provider, webhook or charging path. DEMO_PAYMENTS=true is rejected at startup. Require a reviewed provider adapter, verified events and an external sandbox rehearsal before enablement.
