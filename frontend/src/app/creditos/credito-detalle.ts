import { CurrencyPipe, DatePipe, PercentPipe } from '@angular/common';
import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { CreditosApi } from '../core/api';
import { ErrorApi, leerError } from '../core/errores';
import { Credito, Cuota, Pago, Tabla } from '../core/modelos';
import { Transaccion } from '../core/transaccion';
import { ErrorComponent, EstadoComponent } from '../core/ui';
import { TablaAmortizacion } from './tabla-amortizacion';

const REGLAS: Record<string, string> = {
  SOCIO_ACTIVO: 'Socio activo',
  CUENTA_VALIDA: 'Cuenta de ahorro válida',
  ANTIGUEDAD_MINIMA: 'Antigüedad mínima',
  ENCAJE: 'Encaje en ahorros',
  CAPACIDAD_PAGO: 'Capacidad de pago',
};

@Component({
  imports: [FormsModule, RouterLink, CurrencyPipe, DatePipe, PercentPipe, ErrorComponent, EstadoComponent, TablaAmortizacion],
  template: `
    <app-error [error]="error()" />
    @if (credito(); as c) {
      <header class="cabecera">
        <h1>Crédito #{{ c.id }} <app-estado [valor]="c.estado" /></h1>
        <span><a [routerLink]="['/socios', c.socioId]">Socio</a> · <a [routerLink]="['/cuentas', c.cuentaId]">Cuenta</a></span>
      </header>
      <dl class="ficha">
        <dt>Producto</dt><dd>{{ c.producto }}</dd>
        <dt>Monto</dt><dd>{{ c.monto | currency: 'USD' }}</dd>
        <dt>Tasa anual</dt><dd>{{ c.tasaAnual / 100 | percent: '1.2-2' }}</dd>
        <dt>Plazo</dt><dd>{{ c.plazoMeses }} meses ({{ c.metodo === 'FRANCES' ? 'francés' : 'alemán' }})</dd>
        <dt>Cuota máxima</dt><dd>{{ c.cuotaMaxima | currency: 'USD' }}</dd>
        <dt>Solicitado</dt><dd>{{ c.fechaSolicitud | date: 'medium' }}</dd>
        @if (c.fechaResolucion) { <dt>Resuelto</dt><dd>{{ c.fechaResolucion | date: 'medium' }}</dd> }
        @if (c.fechaDesembolso) { <dt>Desembolsado</dt><dd>{{ c.fechaDesembolso }}</dd> }
        @if (c.motivoRechazo) { <dt>Motivo de rechazo</dt><dd>{{ c.motivoRechazo }}</dd> }
      </dl>

      <section>
        <h2>Evaluación de reglas</h2>
        <ul class="reglas">
          @for (r of c.evaluacion; track r.regla) {
            <li [class.ok]="r.cumple" [class.falla]="!r.cumple">
              <b>{{ r.cumple ? '✔' : '✘' }} {{ nombreRegla(r.regla) }}</b> — {{ r.detalle }}
            </li>
          }
        </ul>
      </section>

      @if (c.estado === 'SOLICITADO') {
        <section class="decision">
          <h2>Decisión del asesor</h2>
          @if (!c.cumpleReglas) {
            <p class="alerta aviso">El crédito no cumple todas las reglas; no se puede aprobar.</p>
          }
          <div class="acciones">
            <button type="button" [disabled]="!c.cumpleReglas || ocupado()" (click)="aprobar()">Aprobar</button>
            <input name="motivo" [(ngModel)]="motivo" placeholder="Motivo del rechazo" maxlength="255" />
            <button type="button" class="peligro" [disabled]="!motivo.trim() || ocupado()" (click)="rechazar()">Rechazar</button>
          </div>
        </section>
      }
      @if (c.estado === 'APROBADO') {
        <section class="decision">
          <h2>Desembolso</h2>
          <p>Acredita {{ c.monto | currency: 'USD' }} en la cuenta del socio y genera las cuotas.
            Si falla, el crédito sigue aprobado y puede reintentar sin riesgo de duplicar.</p>
          <button type="button" [disabled]="ocupado()" (click)="desembolsar()">Desembolsar</button>
        </section>
      }

      @if (cuotas().length) {
        <section>
          <header class="cabecera">
            <h2>Cuotas</h2>
            @if (c.estado === 'DESEMBOLSADO' && siguiente(); as s) {
              <button type="button" [disabled]="pago.enCurso()" (click)="pagar()">
                {{ pago.pendiente() ? 'Reintentar pago' : 'Pagar cuota ' + s.numero + ' (' + (s.total | currency: 'USD') + ')' }}
              </button>
            }
          </header>
          @if (pago.pendiente()) {
            <p class="alerta aviso">El pago quedó sin confirmar. Reintente: se usa el mismo identificador y no se cobrará
              dos veces. Si no reintenta, el reconciliador lo completará en unos minutos.</p>
          }
          <app-error [error]="pago.error()" />
          <app-tabla-amortizacion [cuotas]="cuotas()" />
        </section>
      } @else if (tabla(); as t) {
        <section>
          <h2>Tabla de amortización proyectada</h2>
          <app-tabla-amortizacion [cuotas]="t.cuotas" [resumen]="t" />
        </section>
      }

      @if (pagos().length) {
        <section>
          <h2>Pagos</h2>
          <table>
            <thead><tr><th>Fecha</th><th>Cuota</th><th class="num">Monto</th><th>Estado</th><th>Detalle</th></tr></thead>
            <tbody>
              @for (p of pagos(); track p.id) {
                <tr>
                  <td>{{ p.creadoEn | date: 'short' }}</td><td>{{ p.numeroCuota }}</td>
                  <td class="num">{{ p.monto | currency: 'USD' }}</td>
                  <td><app-estado [valor]="p.estado" /></td><td>{{ p.detalle }}</td>
                </tr>
              }
            </tbody>
          </table>
        </section>
      }
    }
  `,
})
export class CreditoDetalle implements OnInit {
  id = input.required<string>();
  private api = inject(CreditosApi);
  credito = signal<Credito | null>(null);
  tabla = signal<Tabla | null>(null);
  cuotas = signal<Cuota[]>([]);
  pagos = signal<Pago[]>([]);
  siguiente = computed(() => this.cuotas().find((c) => c.estado === 'PENDIENTE') ?? null);
  error = signal<ErrorApi | null>(null);
  ocupado = signal(false);
  pago = new Transaccion<Pago>();
  motivo = '';

  ngOnInit() { this.cargar(); }

  nombreRegla(r: string) { return REGLAS[r] ?? r; }

  cargar() {
    const id = +this.id();
    forkJoin({ c: this.api.obtener(id), t: this.api.tabla(id), cuotas: this.api.cuotas(id), pagos: this.api.pagos(id) })
      .subscribe({
        next: ({ c, t, cuotas, pagos }) => {
          this.credito.set(c); this.tabla.set(t); this.cuotas.set(cuotas); this.pagos.set(pagos);
        },
        error: (e) => this.error.set(leerError(e)),
      });
  }

  private accion(op: ReturnType<CreditosApi['aprobar']>) {
    this.ocupado.set(true);
    this.error.set(null);
    op.subscribe({
      next: () => { this.ocupado.set(false); this.cargar(); },
      error: (e) => { this.ocupado.set(false); this.error.set(leerError(e)); },
    });
  }

  aprobar() { this.accion(this.api.aprobar(+this.id())); }
  rechazar() { this.accion(this.api.rechazar(+this.id(), this.motivo.trim())); }
  desembolsar() { this.accion(this.api.desembolsar(+this.id())); }

  pagar() {
    const id = +this.id();
    this.pago.ejecutar((tx) => this.api.pagar(id, tx), (p) => {
      // FALLIDO/REVERSADO llegan como 200 con el pago: se muestra en el historial
      if (p.estado !== 'CONFIRMADO') this.error.set({ status: 200, mensaje: `Pago ${p.estado}: ${p.detalle ?? ''}`, campos: {} });
      this.cargar();
    }, () => this.cargar()); // el historial muestra el pago PENDIENTE o FALLIDO
  }
}
