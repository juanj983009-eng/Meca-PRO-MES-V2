import { describe, it, expect } from 'vitest';
import {
  parseDecimalToScaledInt,
  isQuantityBalanceValid,
  formatQuantity,
} from './qualityDecimals';

describe('qualityDecimals utility', () => {
  describe('parseDecimalToScaledInt', () => {
    it('handles integers and decimals to 3 decimal places', () => {
      expect(parseDecimalToScaledInt(10)).toBe(10000);
      expect(parseDecimalToScaledInt('10')).toBe(10000);
      expect(parseDecimalToScaledInt('0.1')).toBe(100);
      expect(parseDecimalToScaledInt('0.2')).toBe(200);
      expect(parseDecimalToScaledInt('0.3')).toBe(300);
      expect(parseDecimalToScaledInt('1.125')).toBe(1125);
      expect(parseDecimalToScaledInt('2.375')).toBe(2375);
      expect(parseDecimalToScaledInt('3.500')).toBe(3500);
      expect(parseDecimalToScaledInt('3.5')).toBe(3500);
    });

    it('handles empty, null, and undefined values safely', () => {
      expect(parseDecimalToScaledInt('')).toBe(0);
      expect(parseDecimalToScaledInt(null)).toBe(0);
      expect(parseDecimalToScaledInt(undefined)).toBe(0);
      expect(parseDecimalToScaledInt('invalid')).toBe(0);
    });
  });

  describe('isQuantityBalanceValid', () => {
    it('validates 0.1 + 0.2 = 0.3 without floating point error', () => {
      // In raw JS, 0.1 + 0.2 === 0.30000000000000004 !== 0.3
      expect(isQuantityBalanceValid('0.3', '0.1', '0.2')).toBe(true);
      expect(isQuantityBalanceValid(0.3, 0.1, 0.2)).toBe(true);
    });

    it('validates 3-decimal place precision (1.125 + 2.375 = 3.500)', () => {
      expect(isQuantityBalanceValid('3.500', '1.125', '2.375')).toBe(true);
      expect(isQuantityBalanceValid('3.5', '1.125', '2.375')).toBe(true);
      expect(isQuantityBalanceValid(3.5, 1.125, 2.375)).toBe(true);
    });

    it('validates standard integers (8 + 2 = 10)', () => {
      expect(isQuantityBalanceValid('10', '8', '2')).toBe(true);
      expect(isQuantityBalanceValid(10, 8, 2)).toBe(true);
    });

    it('rejects mismatching balance (0.1 + 0.2 !== 0.35)', () => {
      expect(isQuantityBalanceValid('0.35', '0.1', '0.2')).toBe(false);
      expect(isQuantityBalanceValid('10', '7', '2')).toBe(false);
    });

    it('rejects non-positive inspected quantity or negative quantities', () => {
      expect(isQuantityBalanceValid('0', '0', '0')).toBe(false);
      expect(isQuantityBalanceValid('-10', '-5', '-5')).toBe(false);
      expect(isQuantityBalanceValid('10', '-2', '12')).toBe(false);
    });
  });

  describe('formatQuantity', () => {
    it('formats numbers with maximum 3 decimal places stripping trailing zeros', () => {
      expect(formatQuantity(10)).toBe('10');
      expect(formatQuantity(10.5)).toBe('10.5');
      expect(formatQuantity(10.125)).toBe('10.125');
      expect(formatQuantity('10.500')).toBe('10.5');
      expect(formatQuantity(null)).toBe('0');
      expect(formatQuantity(undefined)).toBe('0');
    });
  });
});
