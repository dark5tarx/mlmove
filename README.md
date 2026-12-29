# MLmove

Daily dummy JSON data, generated on Cloudflare, pulled by an Android app and saved to the phone.

## Structure

- `worker/` — Cloudflare Worker + Workers KV. Cron generates `daily/YYYY-MM-DD.json` at 00:05 UTC.
- `android/` — Kotlin + Compose app. Fetches `/daily/latest`, saves `Download/MLmove/MLmove-YYYY-MM-DD.json`, sends success/error notifications.
- `.github/workflows/android.yml` — builds debug APK artifact on GitHub Actions.

## Data rules

- Deterministic per UTC date (same day → same file).
- One entry per day: `[{ startTime, endTime, count }]`.
- `startTime`/`endTime`: random window inside the UTC day, duration 1h–12h.
- `count`: base 5,000–15,000; ≈15% bonus days add +5,000–10,000.
- Year total ≈ 4.0M points.

## API

Base URL: Worker URL. Auth header: `Authorization: Bearer <API_TOKEN>`.

| Route | Result |
| --- | --- |
| `GET /health` | `{ "ok": true }` (no auth) |
| `GET /daily/:date` | Day array; header `X-Data-Date` |
| `GET /daily/latest` | Today's UTC day array; header `X-Data-Date` |
| `GET /year/:year` | `{ year, days, totalPoints, averagePoints }` |
| `GET /status` | Last cron run / success / error |

## Worker local dev

```bash
cd worker
npm install
cp .dev.vars.example .dev.vars   # set API_TOKEN
npm test
npm run typecheck
npm run dev
```

Test with: `curl -H "Authorization: Bearer <token>" http://localhost:8787/daily/latest`

## Worker deploy

```bash
cd worker
npx wrangler secret put API_TOKEN
npm run deploy
```

KV namespace `mlmove-data` is bound as `DATA` in `wrangler.jsonc`.

## Android

Enter the Worker URL and token in the app Settings, tap Save, then Sync now.

- Saves to `Download/MLmove/`.
- Daily WorkManager run at ~00:10 UTC + catch-up on app open.
- Notifications: `sync_ok` (low), `sync_error` (high).
- APK: push to `main` or run the `Android APK` workflow manually. Build attaches `mlmove-debug.apk` to a GitHub Release (`android-build-<run>`) and uploads the `mlmove-debug-apk` artifact.
