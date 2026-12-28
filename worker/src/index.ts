import {
  generateDay,
  generateYear,
  isValidDate,
  summarizeYear,
  todayUtc,
  type DayEntry,
} from "./generator";

export interface Env {
  DATA: R2Bucket;
  API_TOKEN: string;
}

export interface StatusRecord {
  lastRunAt: string | null;
  lastSuccessDate: string | null;
  lastError: string | null;
  updatedAt: string | null;
}

const JSON_HEADERS = {
  "content-type": "application/json; charset=utf-8",
  "cache-control": "no-store",
};

function jsonResponse(body: unknown, status = 200, extraHeaders: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...JSON_HEADERS, ...extraHeaders },
  });
}

function timingSafeEqual(a: string, b: string): boolean {
  const enc = new TextEncoder();
  const left = enc.encode(a);
  const right = enc.encode(b);
  let diff = left.length ^ right.length;
  const len = Math.max(left.length, right.length);
  for (let i = 0; i < len; i++) {
    diff |= (left[i] ?? 0) ^ (right[i] ?? 0);
  }
  return diff === 0;
}

export function isAuthorized(request: Request, env: Env): boolean {
  const header = request.headers.get("authorization") ?? "";
  if (!header.startsWith("Bearer ")) return false;
  const token = header.slice("Bearer ".length);
  if (!env.API_TOKEN || !token) return false;
  return timingSafeEqual(token, env.API_TOKEN);
}

async function readStatus(env: Env): Promise<StatusRecord> {
  const obj = await env.DATA.get("status.json");
  if (!obj) {
    return { lastRunAt: null, lastSuccessDate: null, lastError: null, updatedAt: null };
  }
  try {
    return (await obj.json()) as StatusRecord;
  } catch {
    return { lastRunAt: null, lastSuccessDate: null, lastError: null, updatedAt: null };
  }
}

async function putDaily(env: Env, date: string, data: DayEntry[]): Promise<void> {
  await env.DATA.put(`daily/${date}.json`, JSON.stringify(data), {
    httpMetadata: { contentType: "application/json; charset=utf-8" },
  });
}

async function getOrCreateDaily(env: Env, date: string): Promise<DayEntry[]> {
  const existing = await env.DATA.get(`daily/${date}.json`);
  if (existing) {
    try {
      return (await existing.json()) as DayEntry[];
    } catch {
      // Corrupt object; fall through and regenerate.
    }
  }
  const data = generateDay(date);
  await putDaily(env, date, data);
  return data;
}

async function handleRequest(request: Request, env: Env): Promise<Response> {
  const url = new URL(request.url);
  const path = url.pathname.replace(/\/+$/, "") || "/";

  if (request.method !== "GET") {
    return jsonResponse({ error: "method_not_allowed" }, 405);
  }

  if (path === "/health") {
    return jsonResponse({ ok: true });
  }

  if (!isAuthorized(request, env)) {
    return jsonResponse({ error: "unauthorized" }, 401);
  }

  if (path === "/daily/latest") {
    const date = todayUtc();
    const data = await getOrCreateDaily(env, date);
    return jsonResponse(data, 200, { "x-data-date": date });
  }

  const dailyMatch = path.match(/^\/daily\/(\d{4}-\d{2}-\d{2})$/);
  if (dailyMatch) {
    const date = dailyMatch[1];
    if (!isValidDate(date)) {
      return jsonResponse({ error: "invalid_date" }, 400);
    }
    const data = await getOrCreateDaily(env, date);
    return jsonResponse(data, 200, { "x-data-date": date });
  }

  const yearMatch = path.match(/^\/year\/(\d{4})$/);
  if (yearMatch) {
    const year = Number(yearMatch[1]);
    if (year < 1970 || year > 9999) {
      return jsonResponse({ error: "invalid_year" }, 400);
    }
    const summary = summarizeYear(generateYear(year));
    return jsonResponse({ year, ...summary });
  }

  if (path === "/status") {
    return jsonResponse(await readStatus(env));
  }

  return jsonResponse({ error: "not_found" }, 404);
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    try {
      return await handleRequest(request, env);
    } catch (err) {
      const message = err instanceof Error ? err.message : String(err);
      return jsonResponse({ error: "internal_error", message }, 500);
    }
  },

  async scheduled(controller: ScheduledController, env: Env): Promise<void> {
    const now = new Date(controller.scheduledTime ?? Date.now());
    const runAt = now.toISOString();
    const date = todayUtc(now.getTime());
    const previous = await readStatus(env);

    try {
      const data = generateDay(date);
      await putDaily(env, date, data);
      const status: StatusRecord = {
        lastRunAt: runAt,
        lastSuccessDate: date,
        lastError: null,
        updatedAt: runAt,
      };
      await env.DATA.put("status.json", JSON.stringify(status), {
        httpMetadata: { contentType: "application/json; charset=utf-8" },
      });
    } catch (err) {
      const message = err instanceof Error ? err.message : String(err);
      const status: StatusRecord = {
        lastRunAt: runAt,
        lastSuccessDate: previous.lastSuccessDate,
        lastError: message,
        updatedAt: runAt,
      };
      await env.DATA.put("status.json", JSON.stringify(status), {
        httpMetadata: { contentType: "application/json; charset=utf-8" },
      });
      throw err;
    }
  },
};
