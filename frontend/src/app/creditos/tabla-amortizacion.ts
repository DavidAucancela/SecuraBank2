import { CurrencyPipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { Cuota, CuotaProyectada, Tabla } from '../core/modelos';
import { EstadoComponent } from '../core/ui';

@Component({
  selector: 'app-tabla-amortizacion',
  imports: [CurrencyPipe, EstadoComponent],
  template: `
    @if (resumen(); as t) {
      <dl class="resumen">
        <div><dt>Método</dt><dd>{{ t.metodo === 'FRANCES' ? 'Francés (cuota fija)' : 'Alemán (capital fijo)' }}</dd></div>
        <div><dt>Cuota máxima</dt><dd>{{ t.cuotaMaxima | currency: 'USD' }}</dd></div>
        <div><dt>Total interés</dt><dd>{{ t.totalInteres | currency: 'USD' }}</dd></div>
        <div><dt>Total a pagar</dt><dd>{{ t.totalPagar | currency: 'USD' }}</dd></div>
      </dl>
    }
    <div class="scroll">
      <table>
        <thead><tr>
          <th>#</th><th>Vence</th><th class="num">Capital</th><th class="num">Interés</th>
          <th class="num">Cuota</th><th class="num">Saldo</th>@if (conEstado()) { <th>Estado</th> }
        </tr></thead>
        <tbody>
          @for (c of cuotas(); track c.numero) {
            <tr>
              <td>{{ c.numero }}</td><td>{{ c.fechaVencimiento }}</td>
              <td class="num">{{ c.capital | currency: 'USD' }}</td>
              <td class="num">{{ c.interes | currency: 'USD' }}</td>
              <td class="num">{{ c.total | currency: 'USD' }}</td>
              <td class="num">{{ c.saldoCapital | currency: 'USD' }}</td>
              @if (estado(c); as e) { <td><app-estado [valor]="e" /></td> }
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class TablaAmortizacion {
  cuotas = input.required<(CuotaProyectada | Cuota)[]>();
  resumen = input<Tabla | null>(null);
  conEstado() { return this.cuotas().some((c) => 'estado' in c); }
  estado(c: CuotaProyectada | Cuota) { return 'estado' in c ? c.estado : null; }
}
