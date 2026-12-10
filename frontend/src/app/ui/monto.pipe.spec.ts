import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es-EC';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MontoPipe } from './monto.pipe';

describe('MontoPipe', () => {
  let pipe: MontoPipe;
  beforeEach(() => {
    registerLocaleData(localeEs);
    TestBed.configureTestingModule({ providers: [MontoPipe, { provide: LOCALE_ID, useValue: 'es-EC' }] });
    pipe = TestBed.inject(MontoPipe);
  });

  it('formatea dólares con separadores de es-EC y dos decimales', () => {
    expect(pipe.transform(1234.5)).toBe('$1.234,50');
    expect(pipe.transform('0')).toBe('$0,00');
  });
  it('usa el signo menos tipográfico para negativos y en modo signo', () => {
    expect(pipe.transform(-40)).toBe('−$40,00');
    expect(pipe.transform(40, 'signo', true)).toBe('+$40,00');
    expect(pipe.transform(40, 'signo', false)).toBe('−$40,00');
  });
  it('muestra una raya si no hay valor', () => {
    expect(pipe.transform(null)).toBe('—');
  });
});
