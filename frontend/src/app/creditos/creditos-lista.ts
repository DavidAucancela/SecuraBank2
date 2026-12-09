import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CreditosApi } from '../core/api';
import { ErrorApi, leerError } from '../core/errores';
import { Credito, EstadoCredito, Pagina } from '../core/modelos';
import { ErrorComponent, EstadoComponent, PaginadorComponent } from '../core/ui';

@Component({
  imports: [FormsModule, RouterLink, CurrencyPipe, DatePipe, ErrorComponent, EstadoComponent, PaginadorComponent],
  template: `
    <header class="cabecera">
      <h1>Créditos</h1>
      <a class="boton" routerLink="/creditos/nuevo">Solicitar crédito</a>
    </header>
    <div class="filtros">
      <label>Estado
        <select name="estado" [(ngModel)]="estado" (ngModelChange)="cargar(0)">
          <option value="">Todos</option>
          @for (e of estados; track e) { <option [value]="e">{{ e }}</option> }
        </select>
      </label>
    </div>
    <app-error [error]="error()" />
    @if (pagina(); as p) {
      <table>
        <thead><tr><th>#</th><th>Socio</th><th>Producto</th><th class="num">Monto</th><th>Plazo</th>
          <th>Reglas</th><th>Solicitud</th><th>Estado</th></tr></thead>
        <tbody>
          @for (c of p.content; track c.id) {
            <tr>
              <td><a [routerLink]="['/creditos', c.id]">{{ c.id }}</a></td>
              <td><a [routerLink]="['/socios', c.socioId]">{{ c.socioId }}</a></td>
              <td>{{ c.producto }}</td>
              <td class="num">{{ c.monto | currency: 'USD' }}</td>
              <td>{{ c.plazoMeses }} m</td>
              <td>{{ c.cumpleReglas ? '✔ Cumple' : '✘ No cumple' }}</td>
              <td>{{ c.fechaSolicitud | date: 'shortDate' }}</td>
              <td><app-estado [valor]="c.estado" /></td>
            </tr>
          } @empty { <tr><td colspan="8" class="vacio">No hay créditos.</td></tr> }
        </tbody>
      </table>
      <app-paginador [pagina]="p.page.number" [total]="p.page.totalPages" (cambio)="cargar($event)" />
    }
  `,
})
export class CreditosLista {
  private api = inject(CreditosApi);
  estados: EstadoCredito[] = ['SOLICITADO', 'APROBADO', 'RECHAZADO', 'DESEMBOLSADO', 'CANCELADO'];
  estado: EstadoCredito | '' = '';
  pagina = signal<Pagina<Credito> | null>(null);
  error = signal<ErrorApi | null>(null);

  constructor() { this.cargar(0); }

  cargar(page: number) {
    this.api.listar(page, null, this.estado).subscribe({
      next: (p) => { this.pagina.set(p); this.error.set(null); },
      error: (e) => this.error.set(leerError(e)),
    });
  }
}
