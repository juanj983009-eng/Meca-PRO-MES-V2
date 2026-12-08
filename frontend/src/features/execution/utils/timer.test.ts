import { describe, it, expect } from 'vitest';
import { formatElapsedTime } from './timer';

describe('formatElapsedTime', () => {
  const baseTime = 1700000000000;

  it('formats 0 seconds as 00:00:00', () => {
    expect(formatElapsedTime(baseTime, baseTime)).toBe('00:00:00');
  });

  it('formats 59 seconds as 00:00:59', () => {
    expect(formatElapsedTime(baseTime, baseTime + 59 * 1000)).toBe('00:00:59');
  });

  it('formats 60 seconds as 00:01:00', () => {
    expect(formatElapsedTime(baseTime, baseTime + 60 * 1000)).toBe('00:01:00');
  });

  it('formats 3661 seconds as 01:01:01 (1 hour, 1 minute, 1 second)', () => {
    expect(formatElapsedTime(baseTime, baseTime + 3661 * 1000)).toBe(
      '01:01:01',
    );
  });

  it('formats > 24 hours without wrapping (e.g. 25h = 90000s -> 25:00:00)', () => {
    expect(formatElapsedTime(baseTime, baseTime + 25 * 3600 * 1000)).toBe(
      '25:00:00',
    );
  });

  it('formats > 100 hours without wrapping (e.g. 102:15:30)', () => {
    const elapsedMs = (102 * 3600 + 15 * 60 + 30) * 1000;
    expect(formatElapsedTime(baseTime, baseTime + elapsedMs)).toBe('102:15:30');
  });

  it('handles Date objects and ISO strings', () => {
    const date = new Date(baseTime);
    expect(formatElapsedTime(date, baseTime + 125 * 1000)).toBe('00:02:05');

    const iso = date.toISOString();
    expect(formatElapsedTime(iso, baseTime + 125 * 1000)).toBe('00:02:05');
  });

  it('returns 00:00:00 for invalid dates or future timestamps', () => {
    expect(formatElapsedTime('invalid-date', baseTime)).toBe('00:00:00');
    expect(formatElapsedTime(baseTime + 5000, baseTime)).toBe('00:00:00');
  });
});
