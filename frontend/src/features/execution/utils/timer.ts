/**
 * Formats elapsed time since startedAt in HH:MM:SS format.
 * Supports intervals < 1m, > 1h, and > 24h without wrapping.
 *
 * @param startedAt ISO timestamp string, Date, or millisecond epoch number
 * @param now Optional reference timestamp in milliseconds (defaults to Date.now())
 * @returns Formatted time string "HH:MM:SS"
 */
export function formatElapsedTime(
  startedAt: string | Date | number,
  now: number | Date = Date.now(),
): string {
  let startMs: number;
  if (typeof startedAt === 'number') {
    startMs = startedAt;
  } else if (startedAt instanceof Date) {
    startMs = startedAt.getTime();
  } else {
    startMs = new Date(startedAt).getTime();
  }

  const nowMs = typeof now === 'number' ? now : now.getTime();

  if (isNaN(startMs) || isNaN(nowMs)) {
    return '00:00:00';
  }

  const diffMs = Math.max(0, nowMs - startMs);
  const totalSeconds = Math.floor(diffMs / 1000);

  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;

  const hh = String(hours).padStart(2, '0');
  const mm = String(minutes).padStart(2, '0');
  const ss = String(seconds).padStart(2, '0');

  return `${hh}:${mm}:${ss}`;
}

/**
 * Formats a duration in seconds into HH:MM:SS or MM:SS format.
 *
 * @param seconds Duration in seconds
 * @returns Formatted duration string
 */
export function formatDowntimeDuration(
  seconds: number | null | undefined,
): string {
  if (seconds === null || seconds === undefined) {
    return '—';
  }
  const hrs = Math.floor(seconds / 3600);
  const mins = Math.floor((seconds % 3600) / 60);
  const secs = seconds % 60;

  const pad = (n: number) => n.toString().padStart(2, '0');

  if (hrs > 0) {
    return `${pad(hrs)}:${pad(mins)}:${pad(secs)}`;
  }
  return `${pad(mins)}:${pad(secs)}`;
}
