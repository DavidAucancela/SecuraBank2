import { DecimalPipe, PercentPipe } from '@angular/common';
import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { IconoSvg } from '../ui/icono';
import { firstValueFrom, switchMap, timer } from 'rxjs';
import { CreditosApi, CuentasApi, SociosApi } from '../core/api';
import { Sesion } from '../auth/sesion';
import { ErrorApi, leerError } from '../core/errores';
import { Cuenta, Metodo, Socio } from '../core/modelos';
import {
  Avatar, Avisos, Boton, Campo, ChipEstado, Confirmacion, Control, Encabezado, ErrorComponent, Icono, MontoPipe, Vacio,
} from '../ui';
import { nombreRegla } from './reglas';
import { TablaAmortizacion } from './tabla-amortizacion';

@Component({
  imports: [
    FormsModule, DecimalPipe, PercentPipe, IconoSvg, Avatar, Boton, Campo, ChipEstado, Control, Encabezado, ErrorComponent, MontoPipe,
    TablaAmortizacion, Vacio,
  ],
  template: `
    <app-encabezado titulo="Solicitud de crédito" [volver]="['/creditos']" textoVolver="Créditos"
                    subtitulo="Simula las condiciones y registra la solicitud. El sistema evalúa las reglas y un asesor la decide." />
    <app-error [error]="error()" />

    <div class="disposicion">
      <div class="pila">
        <section class="tarjeta">
          <div class="tarjeta-cabecera"><h2>1. Socio y cuenta</h2></div>
          <div class="tarjeta-cuerpo pila">
            <form class="fila" style="align-items: flex-end" (ngSubmit)="buscarSocio()">
              <app-campo etiqueta="Cédula del socio" style="flex: 1">
                <input appControl name="cedula" [(ngModel)]="cedula" inputmode="numeric" maxlength="10" />
              </app-campo>
              <button appBoton variante="secundario" type="submit">
                <svg [appIcono]="icono.buscar" size="16"></svg>Buscar
              </button>
            </form>
            @if (socio(); as s) {
              <div class="socio">
                <app-avatar [nombre]="s.nombres + ' ' + s.apellidos" />
                <div class="lineas">
                  <b>{{ s.apellidos }} {{ s.nombres }}</b>
                  <span class="texto-tenue">Ingresos {{ s.ingresosMensuales | monto }} · cédula {{ s.cedula }}</span>
                </div>
                <app-chip-estado [valor]="s.estado" />
              </div>
              <app-campo etiqueta="Cuenta de desembolso y pago" ayuda="El crédito se acredita aquí y las cuotas se debitan de esta cuenta">
                <select appControl name="cuenta" [ngModel]="cuentaId()" (ngModelChange)="cuentaId.set($event)">
                  @for (c of cuentas(); track c.id) {
                    <option [ngValue]="c.id">{{ c.numeroCuenta }} — saldo {{ c.saldo | monto }}</option>
                  } @empty { <option [ngValue]="null" disabled>El socio no tiene cuentas activas</option> }
                </select>
              </app-campo>
            }
          </div>
        </section>

        <section class="tarjeta">
          <div class="tarjeta-cabecera"><h2>2. Condiciones</h2></div>
          <div class="tarjeta-cuerpo pila">
            <app-campo etiqueta="Producto">
              <select appControl name="producto" [ngModel]="productoId()" (ngModelChange)="productoId.set($event)">
                @for (p of productos.value() ?? []; track p.id) {
                  <option [ngValue]="p.id">{{ p.nombre }} — {{ p.tasaAnual / 100 | percent: '1.2-2' }} anual</option>
                }
              </select>
            </app-campo>
            <div class="rejilla" style="--min: 10rem">
              <app-campo etiqueta="Monto" prefijo="$" [error]="errorMonto()"
                         [ayuda]="producto() ? 'Entre ' + (producto()!.montoMinimo | monto) + ' y ' + (producto()!.montoMaximo | monto) : undefined">
                <input appControl class="num" type="number" name="monto" min="1" step="50" [ngModel]="monto()" (ngModelChange)="monto.set(+$event)" />
              </app-campo>
              <app-campo etiqueta="Plazo (meses)" [error]="errorPlazo()"
                         [ayuda]="producto() ? 'Entre ' + producto()!.plazoMinimo + ' y ' + producto()!.plazoMaximo + ' meses' : undefined">
                <input appControl class="num" type="number" name="plazo" min="1" max="360" [ngModel]="plazo()" (ngModelChange)="plazo.set(+$event)" />
              </app-campo>
            </div>
            <div class="pila" style="--gap: 6px">
              <span class="etiqueta-grupo" id="etiqueta-metodo">Método de amortización</span>
              <div class="segmentado" role="radiogroup" aria-labelledby="etiqueta-metodo">
                <button type="button" role="radio" [attr.aria-checked]="metodo() === 'FRANCES'" (click)="metodo.set('FRANCES')">Francés · cuota fija</button>
                <button type="button" role="radio" [attr.aria-checked]="metodo() === 'ALEMAN'" (click)="metodo.set('ALEMAN')">Alemán · capital fijo</button>
              </div>
            </div>
          </div>
        </section>
      </div>

      <aside class="tarjeta resumen" aria-live="polite">
        <div class="tarjeta-cabecera"><h2>Simulación</h2>@if (simulacion.isLoading()) { <span class="texto-tenue cargando">Calculando…</span> }</div>
        @if (simulacion.hasValue() && simulacion.value(); as t) {
          <div class="tarjeta-cuerpo pila">
            <div>
              <p class="texto-suave">{{ t.metodo === 'FRANCES' ? 'Cuota mensual' : 'Primera cuota (luego baja)' }}</p>
              <p class="cuota monto">{{ t.cuotaMaxima | monto }}</p>
            </div>
            <dl class="lineas-resumen">
              <div><dt>Monto</dt><dd>{{ t.monto | monto }}</dd></div>
              <div><dt>Interés total</dt><dd>{{ t.totalInteres | monto }}</dd></div>
              <div class="total"><dt>Total a pagar</dt><dd>{{ t.totalPagar | monto }}</dd></div>
            </dl>
            @if (cargaSobreIngresos(); as pct) {
              <p class="nota" [class.alta]="pct > 40">La cuota representa el {{ pct | number: '1.0-0' }} % de los ingresos declarados.</p>
            }
            @if (evaluacion.hasValue() && evaluacion.value(); as ev) {
              <div class="evaluacion" [class.falla]="!ev.cumpleReglas">
                <p class="titulo-eval">
                  <svg [appIcono]="ev.cumpleReglas ? icono.exito : icono.error" size="16"></svg>
                  {{ ev.cumpleReglas ? 'Cumple las reglas de aprobación' : 'No cumple todas las reglas' }}
                </p>
                <ul>
                  @for (r of ev.evaluacion; track r.regla) {
                    <li [class.ok]="r.cumple">
                      <svg [appIcono]="r.cumple ? icono.exito : icono.error" size="14"></svg>
                      <span><b>{{ nombreRegla(r.regla) }}</b> · {{ r.detalle }}<span class="sr-only"> ({{ r.cumple ? 'cumple' : 'no cumple' }})</span></span>
                    </li>
                  }
                </ul>
                @if (!ev.cumpleReglas) {
                  <p class="nota">Puede registrarla igual: quedará pendiente y quien la revise deberá rechazarla con un motivo.</p>
                }
              </div>
            } @else if (evaluacion.error()) {
              <p class="nota">No se pudo evaluar de antemano; las reglas se evaluarán al registrar.</p>
            }
            @if (puedeOperar()) {
              <button appBoton bloque tamano="lg" type="button" [disabled]="!puedeSolicitar()" [cargando]="enviando()" (click)="solicitar()">
                <svg [appIcono]="icono.enviar" size="18"></svg>Registrar solicitud
              </button>
            } @else {
              <p class="nota">Modo invitado: puede simular y ver la evaluación, pero no registrar solicitudes.</p>
            }
            @if (!socio()) { <p class="nota">Busca al socio para poder registrar la solicitud.</p> }
          </div>
        } @else if (!simulacion.isLoading()) {
          <app-vacio [icono]="icono.simular" titulo="Completa las condiciones" mensaje="La simulación se actualiza sola al cambiar monto, plazo o método." />
        }
      </aside>
    </div>

    @if (simulacion.hasValue() && simulacion.value(); as t) {
      <section class="tarjeta" style="margin-top: var(--esp-6)">
        <div class="tarjeta-cabecera"><h2>Tabla de amortización proyectada</h2></div>
        <app-tabla-amortizacion [cuotas]="t.cuotas" />
      </section>
    }
  `,
  styles: `
    .disposicion { display: grid; grid-template-columns: 1fr minmax(18rem, 22rem); gap: var(--esp-5); align-items: start; }
    @media (max-width: 960px) { .disposicion { grid-template-columns: 1fr; } }
    .resumen { position: sticky; top: calc(var(--alto-barra) + var(--esp-4)); }
    .socio { display: flex; align-items: center; gap: var(--esp-3); padding: var(--esp-3); border-radius: var(--radio); background: var(--superficie-sutil); }
    .socio .lineas { flex: 1; display: flex; flex-direction: column; font-size: var(--texto-md); }
    .etiqueta-grupo { font-size: var(--texto-sm); font-weight: var(--peso-medio); }
    .cuota { font-size: var(--texto-3xl); font-weight: var(--peso-semi); letter-spacing: -0.02em; }
    .lineas-resumen { display: flex; flex-direction: column; gap: var(--esp-2); padding-top: var(--esp-3); border-top: 1px solid var(--borde); }
    .lineas-resumen div { display: flex; justify-content: space-between; font-size: var(--texto-md); }
    .lineas-resumen dt { color: var(--texto-suave); } .lineas-resumen dd { font-variant-numeric: tabular-nums; }
    .lineas-resumen .total { font-weight: var(--peso-semi); }
    .nota { font-size: var(--texto-sm); color: var(--texto-tenue); } .nota.alta { color: var(--aviso-texto); }
    .cargando { font-size: var(--texto-sm); }
    .evaluacion { padding: var(--esp-3); border-radius: var(--radio); background: var(--exito-suave); display: flex; flex-direction: column; gap: var(--esp-2); }
    .evaluacion.falla { background: var(--aviso-suave); }
    .titulo-eval { display: flex; align-items: center; gap: var(--esp-2); font-weight: var(--peso-semi); font-size: var(--texto-md); }
    .evaluacion ul { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: var(--esp-1); font-size: var(--texto-sm); }
    .evaluacion li { display: flex; gap: var(--esp-2); align-items: flex-start; color: var(--peligro-texto); }
    .evaluacion li.ok { color: var(--texto-suave); }
    .evaluacion li svg { flex-shrink: 0; margin-top: 2px; }
    .evaluacion li.ok svg { color: var(--exito-texto); }
    .evaluacion li b { color: var(--texto); }
  `,
})
export class CreditoSolicitud implements OnInit {
  /** ?socioId= desde la ficha del socio. */
  socioId = input<string>();
  private creditos = inject(CreditosApi);
  private sociosApi = inject(SociosApi);
  private cuentasApi = inject(CuentasApi);
  private router = inject(Router);
  protected puedeOperar = inject(Sesion).puedeOperar;
  private avisos = inject(Avisos);
  private confirmacion = inject(Confirmacion);
  protected icono = Icono;

  protected productos = rxResource({ stream: () => this.creditos.productos() });
  protected productoId = signal<number | null>(null);
  protected producto = computed(() => {
    const ps = this.productos.value() ?? [];
    return ps.find((p) => p.id === (this.productoId() ?? ps[0]?.id)) ?? null;
  });
  protected socio = signal<Socio | null>(null);
  protected cuentas = signal<Cuenta[]>([]);
  protected cuentaId = signal<number | null>(null);
  protected monto = signal(1000);
  protected plazo = signal(12);
  protected metodo = signal<Metodo>('FRANCES');
  protected enviando = signal(false);
  private errorAccion = signal<ErrorApi | null>(null);
  protected cedula = '';

  protected errorMonto = computed(() => {
    const p = this.producto(), m = this.monto();
    if (!p) return null;
    return m < p.montoMinimo || m > p.montoMaximo ? 'Fuera del rango del producto' : null;
  });
  protected errorPlazo = computed(() => {
    const p = this.producto(), n = this.plazo();
    if (!p) return null;
    return !Number.isInteger(n) || n < p.plazoMinimo || n > p.plazoMaximo ? 'Fuera del rango del producto' : null;
  });

  /** Simulación en vivo: se recalcula 350 ms después del último cambio (los cambios intermedios se cancelan). */
  protected simulacion = rxResource({
    params: () => {
      const p = this.producto();
      if (!p || this.errorMonto() || this.errorPlazo() || !(this.monto() > 0)) return undefined;
      return { productoId: p.id, monto: this.monto(), plazoMeses: this.plazo(), metodo: this.metodo() };
    },
    stream: ({ params }) => timer(350).pipe(switchMap(() => this.creditos.simular(params))),
  });

  protected nombreRegla = nombreRegla;

  /**
   * Evaluación previa: con socio y cuenta elegidos, el servidor corre las reglas sin registrar nada, para avisar
   * antes de enviar. Si falla, no estorba: las reglas se evalúan igual al registrar.
   */
  protected evaluacion = rxResource({
    params: () => {
      const s = this.socio(), p = this.producto(), cuenta = this.cuentaId();
      if (!s || !p || cuenta === null || this.errorMonto() || this.errorPlazo() || !(this.monto() > 0)) return undefined;
      return { socioId: s.id, cuentaId: cuenta, productoId: p.id, monto: this.monto(), plazoMeses: this.plazo(), metodo: this.metodo() };
    },
    stream: ({ params }) => timer(500).pipe(switchMap(() => this.creditos.evaluar(params))),
  });

  protected error = computed(() => this.errorAccion() ?? (this.simulacion.error() ? leerError(this.simulacion.error()) : null));

  protected cargaSobreIngresos = computed(() => {
    const s = this.socio(), t = this.simulacion.hasValue() ? this.simulacion.value() : undefined;
    return s && t && Number(s.ingresosMensuales) > 0 ? (Number(t.cuotaMaxima) / Number(s.ingresosMensuales)) * 100 : null;
  });

  protected puedeSolicitar = computed(() =>
    !!this.socio() && this.cuentaId() !== null && !!this.producto() && !this.errorMonto() && !this.errorPlazo() && this.simulacion.hasValue());

  ngOnInit() {
    const id = this.socioId();
    if (id) this.sociosApi.obtener(+id).subscribe({ next: (s) => this.elegirSocio(s), error: (e) => this.errorAccion.set(leerError(e)) });
  }

  buscarSocio() {
    const c = this.cedula.trim();
    if (!c) return;
    this.sociosApi.porCedula(c).subscribe({
      next: (s) => this.elegirSocio(s),
      error: (e) => { this.socio.set(null); this.errorAccion.set(leerError(e)); },
    });
  }

  private elegirSocio(s: Socio) {
    this.errorAccion.set(null);
    this.socio.set(s);
    this.cedula = s.cedula;
    this.cuentasApi.porSocio(s.id).subscribe({
      next: (cs) => {
        const activas = cs.filter((c) => c.estado === 'ACTIVA');
        this.cuentas.set(activas);
        this.cuentaId.set(activas[0]?.id ?? null);
      },
      error: (e) => this.errorAccion.set(leerError(e)),
    });
  }

  async solicitar() {
    const s = this.socio(), p = this.producto(), t = this.simulacion.value();
    const cuenta = this.cuentas().find((c) => c.id === this.cuentaId());
    if (!s || !p || !t || !cuenta) return;
    const fmt = (n: number) => new Intl.NumberFormat('es-EC', { style: 'currency', currency: 'USD' }).format(n);
    const ok = await this.confirmacion.confirmar({
      titulo: 'Registrar solicitud de crédito',
      mensaje: 'Se evaluarán las reglas de aprobación y la solicitud quedará pendiente de decisión.',
      detalles: [
        ['Socio', `${s.apellidos} ${s.nombres}`], ['Producto', p.nombre], ['Monto', fmt(this.monto())],
        ['Plazo', `${this.plazo()} meses`], ['Cuota', fmt(Number(t.cuotaMaxima))], ['Cuenta', cuenta.numeroCuenta],
      ],
      confirmar: 'Registrar',
    });
    if (!ok) return;
    this.enviando.set(true);
    try {
      const c = await firstValueFrom(this.creditos.solicitar({
        socioId: s.id, cuentaId: cuenta.id, productoId: p.id, monto: this.monto(), plazoMeses: this.plazo(), metodo: this.metodo(),
      }));
      this.avisos.exito(`Solicitud #${c.id} registrada`, c.cumpleReglas ? 'Cumple las reglas: lista para decisión.' : 'No cumple todas las reglas.');
      await this.router.navigate(['/creditos', c.id]);
    } catch (e) {
      this.errorAccion.set(leerError(e));
    } finally {
      this.enviando.set(false);
    }
  }
}
