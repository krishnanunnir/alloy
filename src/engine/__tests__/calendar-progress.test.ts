import { afterEach, expect, it, vi } from 'vitest';
import { evalFormulaExpr } from '../core.js';

afterEach(() => { vi.useRealTimers(); });

it.each([
  [2024, 2, 29, 60, 366],
  [2026, 12, 16, 350, 365],
  [2027, 1, 1, 1, 365],
])('reports Android calendar counters on %i-%i-%i', (year, month, day, ordinal, length) => {
  vi.useFakeTimers();
  vi.setSystemTime(new Date(year, month - 1, day, 12));
  expect(evalFormulaExpr('dp(year_day)')).toBe(String(ordinal));
  expect(evalFormulaExpr('dp(year_days)')).toBe(String(length));
});
