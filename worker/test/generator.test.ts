import { describe, expect, it } from "vitest";
import worker from "../src/index";
import {
  DAY_MS,
  MAX_COUNT,
  MAX_DURATION_MS,
  MIN_COUNT,
  MIN_DURATION_MS,
  generateDay,
  generateYear,
  isValidDate,
  summarizeYear,
  type DayEntry,
} from "../src/generator";

class FakeR2 {
  store = new Map<string, string>();
  async get(key: string) {
    const value = this.store.get(key);
    if (value === undefined) return null;
    return {
      json: async () => JSON.parse(value),
      text: async () => value,
    };
  }
  async put(key: string, value: string) {
    this.store.set(key, value);
  }
}

const token = "test-token";

function makeEnv() {
  return { DATA: new FakeR2(), API_TOKEN: token };
}

function authHeaders(t = token) {
  return { authorization: `Bearer ${t}` };
}

async function call(path: string, env: ReturnType<typeof makeEnv>, auth = true) {
  const res = await worker.fetch(
    new Request(`https://example.test${path}`, {
      headers: auth ? authHeaders() : {},
    }),
    env as unknown as Parameters<typeof worker.fetch>[1],
  );
  return res;
}

describe("generateDay", () => {
  it("is deterministic per date", () => {
    expect(generateDay("2025-05-09")).toEqual(generateDay("2025-05-09"));
  });

  it("returns one entry within count and window rules", () => {
    const dates = ["2025-01-01", "2025-05-09", "2026-12-28", "2024-02-29"];
    for (const date of dates) {
      const [entry, ...rest] = generateDay(date);
      expect(rest).toHaveLength(0);
      expect(entry.count).toBeGreaterThanOrEqual(MIN_COUNT);
      expect(entry.count).toBeLessThanOrEqual(MAX_COUNT + 10_000);
      const dayStart = Date.parse(`${date}T00:00:00.000Z`);
      const duration = entry.endTime - entry.startTime;
      expect(duration).toBeGreaterThanOrEqual(MIN_DURATION_MS);
      expect(duration).toBeLessThanOrEqual(MAX_DURATION_MS);
      expect(entry.startTime).toBeGreaterThanOrEqual(dayStart);
      expect(entry.endTime).toBeLessThanOrEqual(dayStart + DAY_MS);
    }
  });

  it("rejects invalid dates", () => {
    expect(() => generateDay("2025-02-30")).toThrow();
    expect(isValidDate("2024-02-29")).toBe(true);
    expect(isValidDate("2025-02-29")).toBe(false);
  });

  it("year total lands near 4M", () => {
    const summary = summarizeYear(generateYear(2026));
    expect(summary.days).toHaveLength(365);
    expect(summary.totalPoints).toBeGreaterThan(3_900_000);
    expect(summary.totalPoints).toBeLessThan(4_200_000);
  });
});

describe("worker routes", () => {
  it("rejects missing or wrong token", async () => {
    const env = makeEnv();
    expect((await call("/daily/2025-05-09", env, false)).status).toBe(401);
    const wrong = await worker.fetch(
      new Request("https://example.test/daily/2025-05-09", { headers: authHeaders("nope") }),
      env as unknown as Parameters<typeof worker.fetch>[1],
    );
    expect(wrong.status).toBe(401);
    expect((await call("/health", env, false)).status).toBe(200);
  });

  it("serves daily and latest with data date header", async () => {
    const env = makeEnv();
    const res = await call("/daily/2025-05-09", env);
    expect(res.status).toBe(200);
    expect(res.headers.get("x-data-date")).toBe("2025-05-09");
    const body = (await res.json()) as DayEntry[];
    expect(body).toEqual(generateDay("2025-05-09"));
    expect(env.DATA.store.has("daily/2025-05-09.json")).toBe(true);

    const latest = await call("/daily/latest", env);
    expect(latest.status).toBe(200);
    expect(latest.headers.get("x-data-date")).toMatch(/^\d{4}-\d{2}-\d{2}$/);
  });

  it("serves year and status", async () => {
    const env = makeEnv();
    const yearRes = await call("/year/2026", env);
    const yearBody = (await yearRes.json()) as { year: number; totalPoints: number; days: unknown[] };
    expect(yearBody.year).toBe(2026);
    expect(yearBody.days).toHaveLength(365);
    expect(yearBody.totalPoints).toBeGreaterThan(3_900_000);

    const statusRes = await call("/status", env);
    expect(await statusRes.json()).toEqual({
      lastRunAt: null,
      lastSuccessDate: null,
      lastError: null,
      updatedAt: null,
    });
  });

  it("scheduled run writes daily file and status", async () => {
    const env = makeEnv();
    await worker.scheduled(
      { scheduledTime: Date.parse("2026-12-28T00:05:00.000Z") } as ScheduledController,
      env as unknown as Parameters<typeof worker.scheduled>[1],
    );
    expect(env.DATA.store.has("daily/2026-12-28.json")).toBe(true);
    const status = JSON.parse(env.DATA.store.get("status.json")!) as Record<string, unknown>;
    expect(status.lastSuccessDate).toBe("2026-12-28");
    expect(status.lastError).toBeNull();
  });
});
