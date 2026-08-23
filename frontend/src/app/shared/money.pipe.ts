import { Pipe, PipeTransform } from '@angular/core';

/**
 * Formats an amount: `"100000000"` becomes `"100.000.000"`.
 *
 * String in, string out, never touching `Number`. DecimalPipe and Intl.NumberFormat both require a
 * number, and a large amount parsed as float64 loses precision. Digit grouping is done directly on
 * the character string instead.
 */
@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    if (value === null || value === undefined || value === '') {
      return '';
    }

    const negative = value.startsWith('-');
    const digits = negative ? value.slice(1) : value;
    const grouped = digits.replace(/\B(?=(\d{3})+(?!\d))/g, '.');

    return negative ? `-${grouped}` : grouped;
  }
}
