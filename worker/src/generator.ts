export interface DayEntry {
  startTime: number;
  endTime: number;
  count: number;
}

export interface YearDay extends DayEntry {
  date: string;
}

export const DAY_MS = 86_400_000;
export const HOUR_MS = 3_600_000;
export const MIN_COUNT = 5_000;
export const MAX_COUNT = 15_000;
export const BONUS_CHANCE = 0.15;
export const BONUS_MIN = 5_000;
export const BONUS_MAX = 10_000;
export const MIN_DURATION_MS = HOUR_MS;
export const MAX_DURATION_MS = 12 * HOUR_MS;

function hashSeed(input: string): number {
  let h = 1779033703 ^ input.length;
  for (let i = 0; i < input.length; i++) {
    h = Math.imul(h ^ input.charCodeAt(i), 3432918353);
    h = (h << 13) | (h >>> 19);
  }
  h = Math.imul(h ^ (h >>> 16), 2246822507);
  h = Math.imul(h ^ (h >>> 13), 3266489909);
  return (h ^ (h >>> 16)) >>> 0;
}

function mulberry32(seed: number): () => number {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function randomInt(rng: () => number, min: number, max: number): number {
  return min + Math.floor(rng() * (max - min + 1));
}

export function isValidDate(date: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return false;
  const [y, m, d] = date.split("-").map(Number);
  const ts = Date.UTC(y, m - 1, d);
  return new Date(ts).toISOString().slice(0, 10) === date;
}

export function dayStartUtc(date: string): number {
  const [y, m, d] = date.split("-").map(Number);
  return Date.UTC(y, m - 1, d);
}

export function toDateUtc(ts: number): string {
  return new Date(ts).toISOString().slice(0, 10);
}

export function todayUtc(now: number = Date.now()): string {
  return toDateUtc(now);
}

export function generateDay(date: string): DayEntry[] {
  if (!isValidDate(date)) {
    throw new Error(`Invalid date: ${date}`);
  }

  const rng = mulberry32(hashSeed(`mlmove:v1:${date}`));
  const startOfDay = dayStartUtc(date);

  const base = randomInt(rng, MIN_COUNT, MAX_COUNT);
  const bonusDay = rng() < BONUS_CHANCE;
  const bonus = bonusDay ? randomInt(rng, BONUS_MIN, BONUS_MAX) : 0;
  const count = base + bonus;

  const duration = randomInt(rng, MIN_DURATION_MS, MAX_DURATION_MS);
  const latestStartOffset = DAY_MS - duration;
  const startOffset = randomInt(rng, 0, latestStartOffset);

  const startTime = startOfDay + startOffset;
  const endTime = startTime + duration;

  return [{ startTime, endTime, count }];
}

export function generateYear(year: number): YearDay[] {
  if (!Number.isInteger(year) || year < 1970 || year > 9999) {
    throw new Error(`Invalid year: ${year}`);
  }
  const days: YearDay[] = [];
  const cursor = new Date(Date.UTC(year, 0, 1));
  while (cursor.getUTCFullYear() === year) {
    const date = cursor.toISOString().slice(0, 10);
    const [entry] = generateDay(date);
    days.push({ date, ...entry });
    cursor.setUTCDate(cursor.getUTCDate() + 1);
  }
  return days;
}

export function summarizeYear(days: YearDay[]): {
  days: YearDay[];
  totalPoints: number;
  averagePoints: number;
} {
  const totalPoints = days.reduce((sum, d) => sum + d.count, 0);
  return {
    days,
    totalPoints,
    averagePoints: days.length ? Math.round((totalPoints / days.length) * 100) / 100 : 0,
  };
}
