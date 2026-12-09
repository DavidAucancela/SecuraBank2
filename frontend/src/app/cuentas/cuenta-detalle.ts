import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, inject, input, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CuentasApi } from '../core/api';
import { ErrorApi, leerError } from '../core/errores';
import { Cuenta, Movimiento, Pagina } from '../core/modelos';
import { Transaccion } from '../core/transaccion';
import { ErrorComponent, EstadoComponent, PaginadorComponent } from '../core/ui';

const SUMA = new Set(['DEPOSITO', 'DESEMBOLSO_CREDITO', 'REVERSO_CREDITO']);

@Component({
  imports: [FormsModule, RouterLink, CurrencyPipe, DatePipe, ErrorComponent, EstadoComponent, PaginadorComponent],
  template: `
    <app-error [error]="error()" />
    @if (cuenta(); as c) {
      <header class="cabecera">
        <h1>Cuenta {{ c.numeroCuenta }} <app-estado [valor]="c.estado" /></h1>
        <a [routerLink]="['/socios', c.socioId]">Ver socio</a>
      </header>
      <p class="saldo">Saldo disponible <strong>{{ c.saldo | currency: 'USD' }}</strong></p>

      @if (c.estado === 'ACTIVA') {
        <form class="operacion" (ngSubmit)="operar()">
          <select name="tipo" [(ngModel)]="tipo" [disabled]="tx.pendiente()">
            <option value="depositos">Depósito</option>
            <option value="retiros">Retiro</option>
          </select>
          <input name="monto" type="number" min="0.01" step="0.01" placeholder="Monto"
                 [(ngModel)]="monto" [disabled]="tx.pendiente()" required />
          <input name="descripcion" placeholder="Descripción (opcional)" maxlength="255"
                 [(ngModel)]="descripcion" [disabled]="tx.pendiente()" />
          <button type="submit" [disabled]="tx.enCurso() || !(monto > 0)">
            {{ tx.pendiente() ? 'Reintentar' : 'Registrar' }}
          </button>
          @if (c.saldo === 0) {
            <button type="button" class="secundario" (click)="cerrar()">Cerrar cuenta</button>
          }
        </form>
        @if (tx.pendiente()) {
          <p class="alerta aviso">No se pudo confirmar la operación. Reintente: se reenvía con el mismo
            identificador, así que no se aplicará dos veces.</p>
        }
        <app-error [error]="tx.error()" />
      }

      <h2>Movimientos</h2>
      @if (movimientos(); as p) {
        <table>
          <thead><tr><th>Fecha</th><th>Tipo</th><th>Descripción</th><th class="num">Monto</th><th class="num">Saldo</th></tr></thead>
          <tbody>
            @for (m of p.content; track m.id) {
              <tr [class.reversado]="m.reversado">
                <td>{{ m.fecha | date: 'short' }}</td>
                <td>{{ m.tipo }}@if (m.reversado) { <small> (reversado)</small> }</td>
                <td>{{ m.descripcion }}</td>
                <td class="num" [class.positivo]="suma(m)" [class.negativo]="!suma(m)">
                  {{ suma(m) ? '+' : '−' }}{{ m.monto | currency: 'USD' }}
                </td>
                <td class="num">{{ m.saldoResultante | currency: 'USD' }}</td>
              </tr>
            } @empty { <tr><td colspan="5" class="vacio">Sin movimientos.</td></tr> }
          </tbody>
        </table>
        <app-paginador [pagina]="p.page.number" [total]="p.page.totalPages" (cambio)="cargarMovimientos($event)" />
      }
    }
  `,
})
export class CuentaDetalle implements OnInit {
  id = input.required<string>();
  private api = inject(CuentasApi);
  cuenta = signal<Cuenta | null>(null);
  movimientos = signal<Pagina<Movimiento> | null>(null);
  error = signal<ErrorApi | null>(null);
  tx = new Transaccion<Movimiento>();
  tipo: 'depositos' | 'retiros' = 'depositos';
  monto = 0;
  descripcion = '';

  ngOnInit() { this.cargar(); }

  suma(m: Movimiento) { return SUMA.has(m.tipo); }

  cargar() {
    this.api.obtener(+this.id()).subscribe({
      next: (c) => this.cuenta.set(c),
      error: (e) => this.error.set(leerError(e)),
    });
    this.cargarMovimientos(0);
  }

  cargarMovimientos(page: number) {
    this.api.movimientos(+this.id(), page).subscribe({
      next: (p) => this.movimientos.set(p),
      error: (e) => this.error.set(leerError(e)),
    });
  }

  operar() {
    const id = +this.id();
    this.tx.ejecutar(
      (txId) => this.api.operar(id, this.tipo, txId, this.monto, this.descripcion || undefined),
      () => { this.monto = 0; this.descripcion = ''; this.cargar(); },
    );
  }

  cerrar() {
    this.api.cerrar(+this.id()).subscribe({
      next: (c) => this.cuenta.set(c),
      error: (e) => this.error.set(leerError(e)),
    });
  }
}
