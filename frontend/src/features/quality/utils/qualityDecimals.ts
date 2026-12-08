/**
 * Meca-PRO MES V2 — Quality Decimal Hardening Utilities
 *
 * Implements scaled integer comparison to eliminate IEEE-754 binary floating-point
 * rounding artifacts (e.g. 0.1 + 0.2 !== 0.3) in client-side visual validation.
 * Uses 3 decimal places matching the backend NUMERIC(..., 3) standard.
 */

export function parseDecimalToScaledInt(
  val: string | number | null | undefined,
  decimals = 3,
): number {
  if (val === null || val === undefined) return 0;
  if (typeof val === 'number') {
    if (isNaN(val)) return 0;
    return Math.round(val * Math.pow(10, decimals));
  }
  const s = String(val).trim();
  if (!s) return 0;
  const num = parseFloat(s);
  if (isNaN(num)) return 0;
  return Math.round(num * Math.pow(10, decimals));
}

export function isQuantityBalanceValid(
  inspected: string | number | null | undefined,
  conforming: string | number | null | undefined,
  nonConforming: string | number | null | undefined,
  decimals = 3,
): boolean {
  const scaledInspected = parseDecimalToScaledInt(inspected, decimals);
  const scaledConforming = parseDecimalToScaledInt(conforming, decimals);
  const scaledNonConforming = parseDecimalToScaledInt(nonConforming, decimals);

  if (scaledInspected <= 0) return false;
  if (scaledConforming < 0 || scaledNonConforming < 0) return false;

  return scaledInspected === scaledConforming + scaledNonConforming;
}

export function formatQuantity(
  val: string | number | null | undefined,
): string {
  if (val === null || val === undefined || val === '') return '0';
  const num = typeof val === 'number' ? val : parseFloat(String(val));
  if (isNaN(num)) return '0';
  return parseFloat(num.toFixed(3)).toString();
}
