import { MoneyPipe } from './money.pipe';

describe('MoneyPipe', () => {
  const pipe = new MoneyPipe();

  it('groups digits in threes with dots', () => {
    expect(pipe.transform('100000000')).toBe('100.000.000');
    expect(pipe.transform('1000')).toBe('1.000');
    expect(pipe.transform('999')).toBe('999');
  });

  it('keeps precision beyond the float64 safe integer limit', () => {
    // 9007199254740993 cannot be represented exactly as a number. The pipe works straight on the
    // string, so the final digit is not swallowed.
    expect(pipe.transform('9007199254740993')).toBe('9.007.199.254.740.993');
  });

  it('handles negatives and empty values', () => {
    expect(pipe.transform('-70000000')).toBe('-70.000.000');
    expect(pipe.transform('')).toBe('');
    expect(pipe.transform(null)).toBe('');
  });
});
