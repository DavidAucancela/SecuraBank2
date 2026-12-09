import { CurrencyPipe } from '@angular/common';
import { Component, inject, input, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CreditosApi, CuentasApi, SociosApi } from '../core/api';
import { ErrorApi, leerError } from '../core/errores';
import { Credito, Cuenta, Socio } from '../core/modelos';
import { ErrorComponent, EstadoComponent } from '../core/ui';

@Component({
  imports: [RouterLink, CurrencyPipe, ErrorComponent, EstadoComponent],
  template: `
    <app-error [error]="error()" />
    @if (socio(); as s) {
      <header class="cabecera">
        <h1>{{ s.apellidos }} {{ s.nombres }} <app-estado [valor]="s.estado" /></h1>
        <div class="acciones">
          <a class="boton secundario" [routerLink]="['/socios', s.id, 'editar']">Editar</a>
          @if (s.estado === 'ACTIVO') {
            <button type="button" class="peligro" (click)="cambiarEstado(false)">Inactivar</button>
          } @else {
            <button type="button" (click)="cambiarEstado(true)">Activar</button>
          }
        </div>
      </header>
      <dl class="ficha">
        <dt>Cédula</dt><dd>{{ s.cedula }}</dd>
        <dt>Email</dt><dd>{{ s.email || '—' }}</dd>
        <dt>Teléfono</dt><dd>{{ s.telefono || '—' }}</dd>
        <dt>Ingresos mensuales</dt><dd>{{ s.ingresosMensuales | currency: 'USD' }}</dd>
        <dt>Fecha de ingreso</dt><dd>{{ s.fechaIngreso }}</dd>
      </dl>

      <section>
        <header class="cabecera">
          <h2>Cuentas de ahorro</h2>
          @if (s.estado === 'ACTIVO') { <button type="button" (click)="abrirCuenta()">Abrir cuenta</button> }
        </header>
        <table>
          <thead><tr><th>Número</th><th>Apertura</th><th class="num">Saldo</th><th>Estado</th></tr></thead>
          <tbody>
            @for (c of cuentas(); track c.id) {
              <tr>
                <td><a [routerLink]="['/cuentas', c.id]">{{ c.numeroCuenta }}</a></td>
                <td>{{ c.fechaApertura }}</td>
                <td class="num">{{ c.saldo | currency: 'USD' }}</td>
                <td><app-estado [valor]="c.estado" /></td>
              </tr>
            } @empty { <tr><td colspan="4" class="vacio">Sin cuentas.</td></tr> }
          </tbody>
        </table>
      </section>

      <section>
        <header class="cabecera">
          <h2>Créditos</h2>
          @if (s.estado === 'ACTIVO') {
            <a class="boton" routerLink="/creditos/nuevo" [queryParams]="{ socioId: s.id }">Solicitar crédito</a>
          }
        </header>
        <table>
          <thead><tr><th>#</th><th>Producto</th><th class="num">Monto</th><th>Plazo</th><th>Estado</th></tr></thead>
          <tbody>
            @for (c of creditos(); track c.id) {
              <tr>
                <td><a [routerLink]="['/creditos', c.id]">{{ c.id }}</a></td>
                <td>{{ c.producto }}</td>
                <td class="num">{{ c.monto | currency: 'USD' }}</td>
                <td>{{ c.plazoMeses }} meses</td>
                <td><app-estado [valor]="c.estado" /></td>
              </tr>
            } @empty { <tr><td colspan="5" class="vacio">Sin créditos.</td></tr> }
          </tbody>
        </table>
      </section>
    }
  `,
})
export class SocioDetalle implements OnInit {
  id = input.required<string>();
  private socios = inject(SociosApi);
  private cuentasApi = inject(CuentasApi);
  private creditosApi = inject(CreditosApi);
  socio = signal<Socio | null>(null);
  cuentas = signal<Cuenta[]>([]);
  creditos = signal<Credito[]>([]);
  error = signal<ErrorApi | null>(null);

  ngOnInit() { this.cargar(); }

  private fallo = (e: unknown) => this.error.set(leerError(e));

  cargar() {
    const id = +this.id();
    this.socios.obtener(id).subscribe({ next: (s) => this.socio.set(s), error: this.fallo });
    this.cuentasApi.porSocio(id).subscribe({ next: (c) => this.cuentas.set(c), error: this.fallo });
    this.creditosApi.listar(0, id).subscribe({ next: (p) => this.creditos.set(p.content), error: this.fallo });
  }

  cambiarEstado(activar: boolean) {
    const id = +this.id();
    this.error.set(null);
    if (activar) {
      this.socios.activar(id).subscribe({ next: (s) => this.socio.set(s), error: this.fallo });
    } else {
      this.socios.inactivar(id).subscribe({ next: () => this.cargar(), error: this.fallo });
    }
  }

  abrirCuenta() {
    this.error.set(null);
    this.cuentasApi.abrir(+this.id()).subscribe({
      next: (c) => this.cuentas.update((cs) => [...cs, c]),
      error: this.fallo,
    });
  }
}
