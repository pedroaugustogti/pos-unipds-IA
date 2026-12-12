/** BRL/USD decimal → cents (int). */
export function toCents(amount) {
  const n = Number(amount);
  if (!Number.isFinite(n)) return 0;
  return Math.round(n * 100);
}

/** cents → decimal string for numeric columns. */
export function fromCents(cents) {
  return (Number(cents) / 100).toFixed(4);
}
