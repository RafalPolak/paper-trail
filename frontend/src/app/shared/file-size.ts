const KILOBYTE = 1024;
const MEGABYTE = KILOBYTE * KILOBYTE;

/** Sizes the way people read them. Even the smallest file has 1 KB. */
export function formatSize(bytes: number): string {
  return bytes < MEGABYTE
    ? `${Math.max(1, Math.round(bytes / KILOBYTE))} KB`
    : `${(bytes / MEGABYTE).toFixed(1)} MB`;
}
