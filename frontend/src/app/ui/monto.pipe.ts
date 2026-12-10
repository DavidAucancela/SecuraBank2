import { formatCurrency } from '@angular/common';
import { inject, LOCALE_ID, Pipe, PipeTransform } from '@angular/core';

/**
 * Formato único para dinero (USD, es-EC): {{ saldo | monto }} → $1.234,56
 * Con 'signo' antepone + o − (para movimientos): {{ m | monto: 'signo' }}.
 */
@Pipe({ name: 'monto' })
export class MontoPipe implements PipeTransform {
  private locale = inject(LOCALE_ID);

  transform(valor: number | string | null | undefined, modo: 'normal' | 'signo' | 'compacto' = 'normal', positivo?: boolean): string {
    if (valor === null || valor === undefined || valor === '') return '—';
    const n = Number(valor);
    if (modo === 'compacto' && Math.abs(n) >= 10_000) {
      return '$' + new Intl.NumberFormat(this.locale, { notation: 'compact', maximumFractionDigits: 1 }).format(n);
    }
    const texto = formatCurrency(Math.abs(n), this.locale, '$', 'USD', '1.2-2');
    if (modo === 'signo') return ((positivo ?? n >= 0) ? '+' : '−') + texto;
    return n < 0 ? '−' + texto : texto;
  }
}
