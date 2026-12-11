import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { disabled, form, FormField, maxLength, min, required, submit, validate } from '@angular/forms/signals';
import { IconoSvg } from '../ui/icono';
import { Sesion } from '../auth/sesion';
import { CuentasApi } from '../core/api';
import { ErrorApi, leerError } from '../core/errores';
import { Movimiento, TipoMovimiento } from '../core/modelos';
import { Transaccion } from '../core/transaccion';
import {
  Alerta, Avisos, Boton, Campo, ChipEstado, Confirmacion, Control, Encabezado, ErrorComponent, Esqueleto, Icono, MontoPipe,
  Paginador, Vacio,
} from '../ui';

const ENTRADAS = new Set<TipoMovimiento>(['DEPOSITO', 'DESEMBOLSO_CREDITO', 'REVERSO_CREDITO']);
const ETIQUETAS: Record<TipoMovimiento, string> = {
  DEPOSITO: 'Depósito',
  RETIRO: 'Retiro',
  DESEMBOLSO_CREDITO: 'Desembolso de crédito',
  PAGO_CREDITO: 'Pago de crédito',
  REVERSO_CREDITO: 'Reverso a favor',
  REVERSO_DEBITO: 'Reverso en contra',
};

type TipoOperacion = 'depositos' | 'retiros';

@Component({
  imports: [
    DatePipe, FormField, IconoSvg, Alerta, Boton, Campo, ChipEstado, Control, Encabezado, ErrorComponent,
    Esqueleto, MontoPipe, Paginador, Vacio,
  ],
  template: `
    <app-error [error]="error()" />
    @if (cuenta.hasValue()) {
      @let c = cuenta.value();
      <app-encabezado [titulo]="'Cuenta ' + c.numeroCuenta" [volver]="['/socios', c.socioId]" textoVolver="Volver al socio"
                      [subtitulo]="'Cuenta de ahorro abierta el ' + (c.fechaApertura | date: 'longDate')">
        <app-chip-estado titulo-extra [valor]="c.estado" />
        @if (c.estado === 'ACTIVA' && +c.saldo === 0 && esAdmin()) {
          <button appBoton acciones variante="peligro-suave" type="button" (click)="cerrar()">Cerrar cuenta</button>
        }
      </app-encabezado>

      <div class="cabecera-cuenta">
        <section class="saldo">
          <p class="etiqueta">Saldo disponible</p>
          <p class="valor monto">{{ c.saldo | monto }}</p>
          <p class="pie mono">Nº {{ c.numeroCuenta }}</p>
        </section>

        @if (c.estado === 'ACTIVA' && puedeOperar()) {
          <form class="tarjeta operacion" novalidate (submit)="operar($event)">
            <div class="tarjeta-cabecera">
              <h2>Nueva operación</h2>
              <div class="segmentado" role="radiogroup" aria-label="Tipo de operación">
                <button type="button" role="radio" [attr.aria-checked]="modelo().tipo === 'depositos'" [disabled]="tx.pendiente()"
                        (click)="cambiarTipo('depositos')">
                  <svg [appIcono]="icono.deposito" size="15"></svg>Depósito
                </button>
                <button type="button" role="radio" [attr.aria-checked]="modelo().tipo === 'retiros'" [disabled]="tx.pendiente()"
                        (click)="cambiarTipo('retiros')">
                  <svg [appIcono]="icono.retiro" size="15"></svg>Retiro
                </button>
              </div>
            </div>
            <div class="tarjeta-cuerpo pila">
              <div class="rejilla" style="--min: 11rem">
                <app-campo etiqueta="Monto" prefijo="$" [campo]="f.monto">
                  <input appControl class="num" type="number" step="0.01" [formField]="f.monto" />
                </app-campo>
                <app-campo etiqueta="Descripción" [opcional]="true" [campo]="f.descripcion">
                  <input appControl [formField]="f.descripcion" placeholder="Ej. depósito en ventanilla" />
                </app-campo>
              </div>
              @if (tx.pendiente()) {
                <app-alerta tono="aviso" titulo="No se pudo confirmar la operación">
                  Reintenta: se reenvía con el mismo identificador, así que no se aplicará dos veces.
                </app-alerta>
              }
              <app-error [error]="tx.error()" />
              <div class="fila" style="justify-content: flex-end">
                <button appBoton type="submit" [cargando]="tx.enCurso()">
                  @if (tx.pendiente()) {
                    <svg [appIcono]="icono.reintentar" size="16"></svg>Reintentar
                  } @else {
                    {{ modelo().tipo === 'depositos' ? 'Registrar depósito' : 'Registrar retiro' }}
                  }
                </button>
              </div>
            </div>
          </form>
        }
      </div>

      <section class="tarjeta">
        <div class="tarjeta-cabecera"><h2>Movimientos</h2></div>
        <div class="tabla-contenedor">
          <table class="tabla">
            <thead>
              <tr><th scope="col">Fecha</th><th scope="col">Tipo</th><th scope="col">Descripción</th><th scope="col">Registró</th><th scope="col" class="num">Monto</th><th scope="col" class="num">Saldo</th></tr>
            </thead>
            @if (movimientos.hasValue()) {
              <tbody>
                @for (m of movimientos.value().content; track m.id) {
                  <tr [class.tachado]="m.reversado">
                    <td>{{ m.fecha | date: 'short' }}</td>
                    <td>
                      <span class="tipo" [class.entrada]="entra(m)">
                        <svg [appIcono]="entra(m) ? icono.deposito : icono.retiro" size="14"></svg>{{ etiqueta(m) }}
                      </span>
                      @if (m.reversado) { <app-chip-estado valor="REVERSADO" /> }
                    </td>
                    <td class="texto-suave">{{ m.descripcion || '—' }}</td>
                    <td class="texto-suave">{{ m.registradoPor || '—' }}</td>
                    <td class="num" [class.positivo]="entra(m)" [class.negativo]="!entra(m)">{{ m.monto | monto: 'signo' : entra(m) }}</td>
                    <td class="num">{{ m.saldoResultante | monto }}</td>
                  </tr>
                }
              </tbody>
            } @else if (movimientos.isLoading()) {
              <tbody appEsqueleto [columnas]="5"></tbody>
            }
          </table>
          @if (movimientos.hasValue() && !movimientos.value().content.length) {
            <app-vacio [icono]="icono.historial" titulo="Sin movimientos" mensaje="Los depósitos, retiros y operaciones de crédito aparecerán aquí." />
          }
        </div>
        @if (movimientos.hasValue()) {
          <app-paginador [pagina]="movimientos.value().page.number" [paginas]="movimientos.value().page.totalPages"
                         [total]="movimientos.value().page.totalElements" [tamano]="movimientos.value().page.size" (cambio)="pagina.set($event)" />
        }
      </section>
    } @else if (cuenta.isLoading()) {
      <div class="pila" aria-busy="true" aria-label="Cargando cuenta">
        <span class="esqueleto" style="width: 18rem; height: 2rem"></span>
        <div class="saldo" style="height: 9rem"></div>
      </div>
    }
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: var(--esp-6); }
    :host > app-encabezado { margin-bottom: 0; }
    .cabecera-cuenta { display: grid; grid-template-columns: minmax(16rem, 22rem) 1fr; gap: var(--esp-5); align-items: start; }
    @media (max-width: 860px) { .cabecera-cuenta { grid-template-columns: 1fr; } }
    .saldo { display: flex; flex-direction: column; gap: var(--esp-1); padding: var(--esp-6); border-radius: var(--radio-xl); color: #fff;
      background: radial-gradient(120% 140% at 100% 0%, var(--petroleo-500) 0%, var(--petroleo-800) 55%, var(--petroleo-950) 100%);
      box-shadow: var(--sombra-2); min-height: 9rem; }
    .saldo .etiqueta { opacity: 0.8; font-size: var(--texto-sm); font-weight: var(--peso-medio); }
    .saldo .valor { font-size: var(--texto-3xl); font-weight: var(--peso-semi); letter-spacing: -0.02em; line-height: 1.15; }
    .saldo .pie { margin-top: auto; opacity: 0.7; font-size: var(--texto-sm); }
    .tipo { display: inline-flex; align-items: center; gap: 6px; margin-right: var(--esp-2); color: var(--peligro-texto); }
    .tipo.entrada { color: var(--exito-texto); }
  `,
})
export class CuentaDetalle {
  id = input.required<string>();
  private api = inject(CuentasApi);
  protected esAdmin = inject(Sesion).esAdmin;
  protected puedeOperar = inject(Sesion).puedeOperar;
  private avisos = inject(Avisos);
  private confirmacion = inject(Confirmacion);
  protected icono = Icono;
  protected pagina = signal(0);
  protected tx = new Transaccion<Movimiento>();
  private errorAccion = signal<ErrorApi | null>(null);

  protected cuenta = rxResource({ params: () => +this.id(), stream: ({ params }) => this.api.obtener(params) });
  protected movimientos = rxResource({
    params: () => ({ id: +this.id(), pagina: this.pagina() }),
    stream: ({ params }) => this.api.movimientos(params.id, params.pagina),
  });

  protected modelo = signal({ tipo: 'depositos' as TipoOperacion, monto: null as number | null, descripcion: '' });
  protected f = form(this.modelo, (p) => {
    required(p.monto, { message: 'Indique el monto' });
    min(p.monto, 0.01, { message: 'El monto debe ser mayor que 0' });
    validate(p.monto, ({ value, valueOf }) => {
      const saldo = this.cuenta.hasValue() ? Number(this.cuenta.value().saldo) : Infinity;
      return valueOf(p.tipo) === 'retiros' && (value() ?? 0) > saldo
        ? { kind: 'saldo', message: 'El monto supera el saldo disponible' } : null;
    });
    maxLength(p.descripcion, 255, { message: 'Máximo 255 caracteres' });
    // Mientras hay un intento con resultado incierto, la operación no se puede cambiar: se reintenta tal cual
    disabled(p.monto, () => this.tx.pendiente());
    disabled(p.descripcion, () => this.tx.pendiente());
  });

  protected error = computed(() => this.errorAccion() ?? (this.cuenta.error() ? leerError(this.cuenta.error()) : null));

  entra(m: Movimiento) { return ENTRADAS.has(m.tipo); }
  etiqueta(m: Movimiento) { return ETIQUETAS[m.tipo]; }

  cambiarTipo(tipo: TipoOperacion) {
    this.modelo.update((m) => ({ ...m, tipo }));
  }

  async operar(evento: Event) {
    evento.preventDefault();
    await submit(this.f, async () => {
      const { tipo, monto, descripcion } = this.modelo();
      const c = this.cuenta.value();
      if (!c || monto === null) return undefined;
      const deposito = tipo === 'depositos';
      // El reintento no vuelve a pedir confirmación: es la misma operación ya confirmada
      if (!this.tx.pendiente()) {
        const resultante = Number(c.saldo) + (deposito ? monto : -monto);
        const fmt = (n: number) => new Intl.NumberFormat('es-EC', { style: 'currency', currency: 'USD' }).format(n);
        const ok = await this.confirmacion.confirmar({
          titulo: deposito ? 'Confirmar depósito' : 'Confirmar retiro',
          detalles: [['Cuenta', c.numeroCuenta], ['Monto', fmt(monto)], ['Saldo actual', fmt(Number(c.saldo))], ['Saldo después', fmt(resultante)]],
          confirmar: deposito ? 'Depositar' : 'Retirar',
        });
        if (!ok) return undefined;
      }
      this.tx.ejecutar(
        (txId) => this.api.operar(c.id, tipo, txId, monto, descripcion || undefined),
        () => {
          this.avisos.exito(deposito ? 'Depósito registrado' : 'Retiro registrado');
          this.modelo.set({ tipo, monto: null, descripcion: '' });
          this.f().reset();
          this.cuenta.reload();
          this.pagina.set(0);
          this.movimientos.reload();
        },
      );
      return undefined;
    });
  }

  async cerrar() {
    const c = this.cuenta.value();
    if (!c) return;
    const ok = await this.confirmacion.confirmar({
      titulo: 'Cerrar cuenta', mensaje: `La cuenta ${c.numeroCuenta} quedará cerrada y no admitirá más operaciones.`,
      confirmar: 'Cerrar cuenta', peligro: true,
    });
    if (!ok) return;
    this.api.cerrar(c.id).subscribe({
      next: () => { this.avisos.exito('Cuenta cerrada'); this.cuenta.reload(); },
      error: (e) => this.errorAccion.set(leerError(e)),
    });
  }
}
