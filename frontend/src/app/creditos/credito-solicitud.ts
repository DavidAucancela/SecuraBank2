import { CurrencyPipe, PercentPipe } from '@angular/common';
import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { CreditosApi, CuentasApi, SociosApi } from '../core/api';
import { ErrorApi, leerError } from '../core/errores';
import { Cuenta, Metodo, Producto, Socio, Tabla } from '../core/modelos';
import { ErrorComponent } from '../core/ui';
import { TablaAmortizacion } from './tabla-amortizacion';

@Component({
  imports: [FormsModule, CurrencyPipe, PercentPipe, ErrorComponent, TablaAmortizacion],
  template: `
    <h1>Solicitud de crédito</h1>
    <app-error [error]="error()" />
    <form class="formulario" (ngSubmit)="simular()">
      <label>Cédula del socio
        <span class="linea">
          <input name="cedula" [(ngModel)]="cedula" maxlength="10" />
          <button type="button" class="secundario" (click)="buscarSocio()">Buscar</button>
        </span>
      </label>
      @if (socio(); as s) {
        <p class="nota">{{ s.apellidos }} {{ s.nombres }} · ingresos {{ s.ingresosMensuales | currency: 'USD' }}</p>
        <label>Cuenta de desembolso y pago
          <select name="cuenta" [(ngModel)]="cuentaId" required>
            @for (c of cuentas(); track c.id) {
              <option [ngValue]="c.id">{{ c.numeroCuenta }} — saldo {{ c.saldo | currency: 'USD' }}</option>
            } @empty { <option [ngValue]="null" disabled>El socio no tiene cuentas activas</option> }
          </select>
        </label>
      }
      <label>Producto
        <select name="producto" [ngModel]="productoId()" (ngModelChange)="productoId.set($event)" required>
          @for (p of productos(); track p.id) {
            <option [ngValue]="p.id">{{ p.nombre }} — {{ p.tasaAnual / 100 | percent: '1.2-2' }} anual</option>
          }
        </select>
      </label>
      @if (producto(); as p) {
        <p class="nota">Monto {{ p.montoMinimo | currency: 'USD' }} a {{ p.montoMaximo | currency: 'USD' }} ·
          plazo {{ p.plazoMinimo }} a {{ p.plazoMaximo }} meses</p>
      }
      <label>Monto <input name="monto" type="number" min="1" step="0.01" [(ngModel)]="monto" required /></label>
      <label>Plazo (meses) <input name="plazo" type="number" min="1" max="360" [(ngModel)]="plazoMeses" required /></label>
      <label>Método de amortización
        <select name="metodo" [(ngModel)]="metodo">
          <option value="FRANCES">Francés (cuota fija)</option>
          <option value="ALEMAN">Alemán (capital fijo, menos interés)</option>
        </select>
      </label>
      <div class="acciones">
        <button type="submit" class="secundario">Simular</button>
        <button type="button" [disabled]="!puedeSolicitar() || enviando()" (click)="solicitar()">Solicitar</button>
      </div>
    </form>
    @if (tabla(); as t) {
      <h2>Simulación</h2>
      <app-tabla-amortizacion [cuotas]="t.cuotas" [resumen]="t" />
    }
  `,
})
export class CreditoSolicitud implements OnInit {
  /** ?socioId= desde el detalle del socio. */
  socioId = input<string>();
  private creditos = inject(CreditosApi);
  private sociosApi = inject(SociosApi);
  private cuentasApi = inject(CuentasApi);
  private router = inject(Router);

  productos = signal<Producto[]>([]);
  productoId = signal<number | null>(null);
  producto = computed(() => this.productos().find((p) => p.id === this.productoId()) ?? null);
  socio = signal<Socio | null>(null);
  cuentas = signal<Cuenta[]>([]);
  tabla = signal<Tabla | null>(null);
  error = signal<ErrorApi | null>(null);
  enviando = signal(false);
  cedula = '';
  cuentaId: number | null = null;
  monto = 1000;
  plazoMeses = 12;
  metodo: Metodo = 'FRANCES';

  ngOnInit() {
    this.creditos.productos().subscribe({
      next: (ps) => { this.productos.set(ps); this.productoId.set(ps[0]?.id ?? null); },
      error: (e) => this.error.set(leerError(e)),
    });
    const id = this.socioId();
    if (id) this.sociosApi.obtener(+id).subscribe({ next: (s) => this.elegirSocio(s), error: (e) => this.error.set(leerError(e)) });
  }

  buscarSocio() {
    this.sociosApi.porCedula(this.cedula.trim()).subscribe({
      next: (s) => this.elegirSocio(s),
      error: (e) => { this.socio.set(null); this.error.set(leerError(e)); },
    });
  }

  private elegirSocio(s: Socio) {
    this.error.set(null);
    this.socio.set(s);
    this.cedula = s.cedula;
    this.cuentasApi.porSocio(s.id).subscribe({
      next: (cs) => {
        const activas = cs.filter((c) => c.estado === 'ACTIVA');
        this.cuentas.set(activas);
        this.cuentaId = activas[0]?.id ?? null;
      },
      error: (e) => this.error.set(leerError(e)),
    });
  }

  puedeSolicitar() { return !!this.socio() && this.cuentaId !== null && this.productoId() !== null && this.monto > 0; }

  private datos() {
    return { productoId: this.productoId()!, monto: this.monto, plazoMeses: this.plazoMeses, metodo: this.metodo };
  }

  simular() {
    if (this.productoId() === null) return;
    this.creditos.simular(this.datos()).subscribe({
      next: (t) => { this.tabla.set(t); this.error.set(null); },
      error: (e) => this.error.set(leerError(e)),
    });
  }

  solicitar() {
    this.enviando.set(true);
    this.creditos.solicitar({ ...this.datos(), socioId: this.socio()!.id, cuentaId: this.cuentaId! }).subscribe({
      next: (c) => this.router.navigate(['/creditos', c.id]),
      error: (e) => { this.error.set(leerError(e)); this.enviando.set(false); },
    });
  }
}
