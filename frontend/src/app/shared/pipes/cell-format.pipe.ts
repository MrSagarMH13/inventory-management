import { Pipe, PipeTransform, inject } from '@angular/core';
import { formatCurrency, formatDate, formatNumber, getCurrencySymbol } from '@angular/common';
import { APP_SETTINGS } from '../../core/config/app.config';
import { CellType } from '../models/table.model';

/** Formats a value by semantic type using the app-wide locale/currency settings. */
@Pipe({ name: 'cellFormat' })
export class CellFormatPipe implements PipeTransform {
  private readonly settings = inject(APP_SETTINGS);

  transform(value: unknown, type: CellType = 'text'): string {
    if (value === null || value === undefined || value === '') {
      return '—';
    }
    const { locale, currency } = this.settings;
    switch (type) {
      case 'currency':
        return formatCurrency(Number(value), locale, getCurrencySymbol(currency, 'narrow', locale), currency, '1.2-2');
      case 'number':
        return formatNumber(Number(value), locale, '1.0-2');
      case 'days': {
        const days = Number(value);
        return `${formatNumber(days, locale, '1.0-1')} ${days === 1 ? 'day' : 'days'}`;
      }
      case 'date':
        return formatDate(String(value), 'mediumDate', locale);
      default:
        return String(value);
    }
  }
}
