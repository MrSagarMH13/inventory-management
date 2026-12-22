import { TestBed } from '@angular/core/testing';
import { APP_SETTINGS, DEFAULT_APP_SETTINGS } from '../../core/config/app.config';
import { CellFormatPipe } from './cell-format.pipe';

describe('CellFormatPipe', () => {
  const pipe = () => TestBed.runInInjectionContext(() => new CellFormatPipe());

  it.each([
    [1249.5, 'currency', '$1,249.50'],
    [0, 'currency', '$0.00'],
    [12345.678, 'number', '12,345.68'],
    [1, 'days', '1 day'],
    [366.4, 'days', '366.4 days'],
    ['2026-01-15', 'date', 'Jan 15, 2026'],
    ['Mouse', 'text', 'Mouse'],
  ] as const)('formats %s as %s', (value, type, expected) => {
    expect(pipe().transform(value, type)).toBe(expected);
  });

  it('renders empty values as an em dash', () => {
    expect(pipe().transform(null)).toBe('—');
    expect(pipe().transform(undefined, 'currency')).toBe('—');
    expect(pipe().transform('')).toBe('—');
  });

  it('uses the configured currency', () => {
    TestBed.configureTestingModule({ providers: [{ provide: APP_SETTINGS, useValue: { ...DEFAULT_APP_SETTINGS, currency: 'EUR' } }] });
    expect(pipe().transform(10, 'currency')).toBe('€10.00');
  });
});
