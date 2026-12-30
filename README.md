# MLmove

Daily dummy JSON data, generated on Cloudflare, pulled by an Android app and saved to the phone.

## Structure

- `worker/` — Cloudflare Worker `mlmove` + Workers KV. Cron generates `daily/YYYY-MM-DD.json` at 00:05 UTC.
- `android/` — Kotlin + Compose app. Fetches `/daily/latest`, saves `Download/MLmove/MLmove-YYYY-MM-DD.json`, sends success/error notifications.
- `.github/workflows/android.yml` — builds the debug APK on GitHub Actions, publishes a GitHub Release, and uploads the `mlmove-apk` artifact.

## Data rules

- Deterministic per UTC date (same day → same file).
- One entry per day: `[{ startTime, endTime, count }]`.
- `startTime`/`endTime`: random window inside the UTC day, duration 1h–12h.
- `count`: base 5,000–9,000; ≈15% bonus days add +5,000–10,000. Total mean ≈ 8,125/day, year total ≈ 2.97M points.
- Seed version: `mlmove:v2:<date>`.

## API

Base URL: deployed Worker URL. Auth header: `Authorization: Bearer <API_TOKEN>`.

| Route | Result |
| --- | --- |
| `GET /health` | `{ "ok": true }` (no auth) |
| `GET /daily/:date` | Day array; header `X-Data-Date`; caches in KV |
| `GET /daily/latest` | Today's UTC day array; header `X-Data-Date`; caches in KV |
| `GET /year/:year` | `{ year, days, totalPoints, averagePoints }` |
| `GET /status` | Last cron run / success / error |

## Cloudflare setup

- Worker name: `mlmove`
- KV namespace: `mlmove-data` bound as `DATA` in `worker/wrangler.jsonc`
- Cron: `5 0 * * *` (00:05 UTC)
- Secret: `API_TOKEN`
- Auto-deploy: Cloudflare GitHub connection on `main`
  - Root directory: `worker`
  - Build command: empty
  - Deploy command: `npx wrangler deploy`
  - Previews: disabled

Set the secret manually with:

```bash
cd worker
npx wrangler secret put API_TOKEN --name mlmove
```

## Worker local dev

```bash
cd worker
npm install
cp .dev.vars.example .dev.vars   # PowerShell: Copy-Item .dev.vars.example .dev.vars
npm test
npm run typecheck
npm run dev
```

Set `API_TOKEN` in `.dev.vars`. Test with:

```bash
curl -H "Authorization: Bearer <token>" http://localhost:8787/daily/latest
```

## Android

- Kotlin + Jetpack Compose, `minSdk 29`, `targetSdk 37`, `compileSdk 37.2`.
- Screen: Status card (last sync, data date, points, saved path, error), Sync now button, Settings card (Server URL, Token, Save folder, Notifications, Save).
- First launch asks `POST_NOTIFICATIONS`.
- Saves to `Download/MLmove/MLmove-YYYY-MM-DD.json` (MediaStore default). Settings → **Choose folder** uses Android SAF to pick another folder before sync (persisted permission); **Default** resets to `Download/MLmove`.
- Daily WorkManager run at ~00:10 UTC + catch-up on app open.
- Notifications: `sync_ok` (low importance), `sync_error` (high importance).

Setup:

1. Install APK from the latest GitHub Release (`android-build-<run>`) or Actions artifact.
2. Open MLmove, allow notifications.
3. Settings → paste Worker URL and `API_TOKEN` → Save → Sync now.

## Android CI

Workflow `Android APK` runs on push to `main` (and manually):

1. Builds debug APK with Gradle `9.9.4`, AGP `9.5.3`, Android SDK platform `37.2`.
2. Stages APK as `mlmove.apk`, uploads `mlmove-apk` artifact.
3. Creates GitHub Release `android-build-<run_number>` with `mlmove.apk` attached.
