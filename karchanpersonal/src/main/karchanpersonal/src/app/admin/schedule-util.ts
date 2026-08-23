/**
 * Human-facing helpers over a scheduled event's raw cron-like fields (doc §15) — a plain-English
 * summary, the next matching fire times, and quick presets. The backend schema is unchanged; the raw
 * fields remain the source of truth.
 *
 * Field conventions mirror the server's `Event.list` match against `java.util.Calendar` exactly:
 *   month     0–11  (0 = January)   ← Calendar.MONTH / JS Date.getMonth()
 *   dayofmonth 1–31
 *   dayofweek 1–7   (1 = Sunday)    ← Calendar.DAY_OF_WEEK; JS getDay()+1
 *   hour      0–23
 *   minute    0–59
 * `null` means "any" (a wildcard). The preview is computed in the browser's local time — advisory only.
 */
export interface ScheduleFields {
  month: number | null;
  dayofmonth: number | null;
  dayofweek: number | null;
  hour: number | null;
  minute: number | null;
}

const WEEKDAYS = ['', 'Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June',
  'July', 'August', 'September', 'October', 'November', 'December'];

function pad(n: number): string {
  return n.toString().padStart(2, '0');
}

/** True if the given instant satisfies every non-null field (the server's match rule). */
export function matchesSchedule(f: ScheduleFields, d: Date): boolean {
  return (f.month === null || d.getMonth() === f.month)
    && (f.dayofmonth === null || d.getDate() === f.dayofmonth)
    && (f.dayofweek === null || (d.getDay() + 1) === f.dayofweek)
    && (f.hour === null || d.getHours() === f.hour)
    && (f.minute === null || d.getMinutes() === f.minute);
}

/** A plain-English description of when the event runs. */
export function describeSchedule(f: ScheduleFields): string {
  let time: string;
  if (f.hour !== null && f.minute !== null) {
    time = `at ${pad(f.hour)}:${pad(f.minute)}`;
  } else if (f.hour !== null) {
    time = `every minute of the ${pad(f.hour)}:00 hour`;
  } else if (f.minute !== null) {
    time = `at ${pad(f.minute)} minutes past every hour`;
  } else {
    time = 'every minute';
  }

  const periods: string[] = [];
  if (f.dayofweek !== null) {
    periods.push(`on ${WEEKDAYS[f.dayofweek] ?? 'an invalid weekday'}`);
  }
  if (f.dayofmonth !== null) {
    periods.push(`on day ${f.dayofmonth} of the month`);
  }
  if (f.month !== null) {
    periods.push(`in ${MONTHS[f.month] ?? 'an invalid month'}`);
  }
  const when = periods.length ? periods.join(', ') : 'every day';
  return `Runs ${when} ${time}.`;
}

/**
 * The next `count` instants (from `from`, default now) at which the event would fire. Scans minute by
 * minute up to a ~90-day cap, so a schedule that never matches within that window returns fewer results.
 */
export function nextRuns(f: ScheduleFields, count = 5, from: Date = new Date()): Date[] {
  const results: Date[] = [];
  const d = new Date(from);
  d.setSeconds(0, 0);
  d.setMinutes(d.getMinutes() + 1);
  const CAP = 130000; // ~90 days of minutes
  for (let i = 0; i < CAP && results.length < count; i++) {
    if (matchesSchedule(f, d)) {
      results.push(new Date(d));
    }
    d.setMinutes(d.getMinutes() + 1);
  }
  return results;
}

export interface SchedulePreset {
  label: string;
  fields: ScheduleFields;
}

/** Common quick-set schedules that populate the raw fields. */
export const SCHEDULE_PRESETS: SchedulePreset[] = [
  { label: 'Every day at 00:00', fields: { month: null, dayofmonth: null, dayofweek: null, hour: 0, minute: 0 } },
  { label: 'Every hour (on the hour)', fields: { month: null, dayofmonth: null, dayofweek: null, hour: null, minute: 0 } },
  { label: 'Every minute', fields: { month: null, dayofmonth: null, dayofweek: null, hour: null, minute: null } },
];
