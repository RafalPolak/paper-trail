const DATE_TIME = new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeStyle: 'short' });
const DATE = new Intl.DateTimeFormat('en-GB', { dateStyle: 'long', timeZone: 'UTC' });
const RELATIVE = new Intl.RelativeTimeFormat('en-GB', { numeric: 'always' });

const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;

/** A moment in the reader's own time zone. */
export function formatDateTime(iso: string): string {
  return DATE_TIME.format(new Date(iso));
}

/** For days without a time, such as a birthday. They are the same day in every time zone. */
export function formatDate(isoDate: string): string {
  return DATE.format(new Date(isoDate));
}

/** Describes the distance between two moments in the largest unit that fits, such as "in 3 days". */
export function formatDistance(to: number, from: number): string {
  const distance = to - from;
  const size = Math.abs(distance);
  if (size < MINUTE) {
    return 'now';
  }
  if (size < HOUR) {
    return RELATIVE.format(Math.trunc(distance / MINUTE), 'minute');
  }
  if (size < 2 * DAY) {
    return RELATIVE.format(Math.trunc(distance / HOUR), 'hour');
  }
  return RELATIVE.format(Math.trunc(distance / DAY), 'day');
}
