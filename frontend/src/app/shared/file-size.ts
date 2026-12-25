const KILOBYTE = 1024;
const MEGABYTE = KILOBYTE * KILOBYTE;

export function formatSize(bytes: number): string {
  return bytes < MEGABYTE
    ? `${Math.max(1, Math.round(bytes / KILOBYTE))} KB`
    : `${(bytes / MEGABYTE).toFixed(1)} MB`;
}
