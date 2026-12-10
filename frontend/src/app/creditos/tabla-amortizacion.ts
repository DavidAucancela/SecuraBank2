import { DatePipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { Cuota, CuotaProyectada, Tabla } from '../core/modelos';
import { ChipEstado, MontoPipe } from '../ui';

@Component({
  selector: 'app-tabla-amortizacion',
  imports: [DatePipe, ChipEstado, MontoPipe],
  template: `
    @if (resumen(); as t) {
      <dl class="resumen">
        <div><dt>Método</dt><dd>{{ t.metodo === 'FRANCES' ? 'Francés · cuota fija' : 'Alemán · capital fijo' }}</dd></div>
        <div><dt>{{ t.metodo === 'FRANCES' ? 'Cuota' : 'Primera cuota' }}</dt><dd>{{ t.cuotaMaxima | monto }}</dd></div>
        <div><dt>Total interés</dt><dd>{{ t.totalInteres | monto }}</dd></div>
        <div><dt>Total a pagar</dt><dd>{{ t.totalPagar | monto }}</dd></div>
      </dl>
    }
    <div class="tabla-contenedor scroll">
      <table class="tabla">
        <caption class="sr-only">Tabla de amortización</caption>
        <thead><tr>
          <th scope="col" class="num">#</th><th scope="col">Vence</th><th scope="col" class="num">Capital</th><th scope="col" class="num">Interés</th>
          <th scope="col" class="num">Cuota</th><th scope="col" class="num">Saldo</th>@if (conEstado()) { <th scope="col">Estado</th> }
        </tr></thead>
        <tbody>
          @for (c of cuotas(); track c.numero) {
            <tr [class.destacada]="c.numero === siguiente()">
              <td class="num">{{ c.numero }}</td>
              <td>{{ c.fechaVencimiento | date: 'mediumDate' }}</td>
              <td class="num">{{ c.capital | monto }}</td>
              <td class="num texto-suave">{{ c.interes | monto }}</td>
              <td class="num"><b>{{ c.total | monto }}</b></td>
              <td class="num texto-suave">{{ c.saldoCapital | monto }}</td>
              @if (estado(c); as e) { <td><app-chip-estado [valor]="e" /></td> }
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
  styles: `
    .resumen { display: grid; grid-template-columns: repeat(auto-fit, minmax(9rem, 1fr)); gap: var(--esp-4);
      padding: var(--esp-4) var(--esp-5); border-bottom: 1px solid var(--borde); background: var(--superficie-sutil); }
    dt { color: var(--texto-tenue); font-size: var(--texto-xs); font-weight: var(--peso-medio); text-transform: uppercase; letter-spacing: 0.04em; }
    dd { font-size: var(--texto-base); font-weight: var(--peso-semi); font-variant-numeric: tabular-nums; }
    .scroll { max-height: 30rem; }
  `,
})
export class TablaAmortizacion {
  cuotas = input.required<(CuotaProyectada | Cuota)[]>();
  resumen = input<Tabla | null>(null);
  protected conEstado = computed(() => this.cuotas().some((c) => 'estado' in c));
  /** Número de la próxima cuota pendiente: se resalta en la tabla. */
  protected siguiente = computed(() => (this.cuotas().find((c) => 'estado' in c && c.estado === 'PENDIENTE') as Cuota | undefined)?.numero);
  protected estado(c: CuotaProyectada | Cuota) { return 'estado' in c ? c.estado : null; }
}
