const EUROS = new Intl.NumberFormat('en-GB', {
  style: 'currency',
  currency: 'EUR',
  maximumFractionDigits: 0,
});

/** For amounts in whole euros. */
export function formatEuros(amount: number): string {
  return EUROS.format(amount);
}
