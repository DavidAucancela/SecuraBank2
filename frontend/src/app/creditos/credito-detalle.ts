import { DatePipe, PercentPipe } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { IconoSvg } from '../ui/icono';
import { forkJoin, Observable } from 'rxjs';
import { Sesion } from '../auth/sesion';
import { CreditosApi } from '../core/api';
import { ErrorApi, leerError } from '../core/errores';
import { Credito, EstadoCredito, Pago } from '../core/modelos';
import { Transaccion } from '../core/transaccion';
import {
  Alerta, Avisos, Boton, ChipEstado, Confirmacion, Encabezado, ErrorComponent, Esqueleto, Icono, Kpi, MontoPipe, Vacio,
} from '../ui';
import { nombreRegla } from './reglas';
import { TablaAmortizacion } from './tabla-amortizacion';

const fmt = (n: number) => new Intl.NumberFormat('es-EC', { style: 'currency', currency: 'USD' }).format(n);

interface Paso { estado: EstadoCredito; etiqueta: string; fecha: string | null; autor: string | null; hecho: boolean; actual: boolean }

@Component({
  imports: [
    DatePipe, PercentPipe, RouterLink, IconoSvg, Alerta, Boton, ChipEstado, Encabezado, ErrorComponent, Esqueleto, Kpi,
    MontoPipe, TablaAmortizacion, Vacio,
  ],
  template: `
    <app-error [error]="error()" />
    @if (datos.hasValue()) {
      @let c = datos.value().credito;
      <app-encabezado [titulo]="'Crédito #' + c.id" [volver]="['/creditos']" textoVolver="Créditos">
        <app-chip-estado titulo-extra [valor]="c.estado" />
        <p subtitulo class="subtitulo">
          {{ c.producto }} · <a [routerLink]="['/socios', c.socioId]">socio {{ c.socioId }}</a> ·
          cuenta <a [routerLink]="['/cuentas', c.cuentaId]">{{ c.cuentaId }}</a>
        </p>
        <!-- Sin permiso de operar (invitado) ningún caso coincide: no se ofrece ninguna acción -->
        @switch (puedeOperar() ? c.estado : null) {
          @case ('SOLICITADO') {
            <ng-container ngProjectAs="[acciones]">
            <button appBoton acciones variante="peligro-suave" type="button" [cargando]="ocupado() === 'rechazar'" (click)="rechazar(c)">
              <svg [appIcono]="icono.rechazar" size="16"></svg>Rechazar
            </button>
            <button appBoton acciones type="button" [disabled]="!c.cumpleReglas || esSolicitante(c)" [cargando]="ocupado() === 'aprobar'" (click)="aprobar(c)"
                    [attr.aria-describedby]="esSolicitante(c) ? 'motivo-cuatro-ojos' : !c.cumpleReglas ? 'motivo-no-aprobable' : null">
              <svg [appIcono]="icono.aprobar" size="16"></svg>Aprobar
            </button>
            </ng-container>
          }
          @case ('APROBADO') {
            <button appBoton acciones type="button" [cargando]="ocupado() === 'desembolsar'" (click)="desembolsar(c)">
              <svg [appIcono]="icono.dinero" size="16"></svg>Desembolsar
            </button>
          }
          @case ('DESEMBOLSADO') {
            @if (siguiente(); as s) {
              <button appBoton acciones type="button" [cargando]="pago.enCurso()" (click)="pagar(c)">
                <svg [appIcono]="pago.pendiente() ? icono.reintentar : icono.pago" size="16"></svg>
                {{ pago.pendiente() ? 'Reintentar pago' : 'Pagar cuota ' + s.numero }}
              </button>
            }
          }
        }
      </app-encabezado>

      <ol class="pasos" aria-label="Estado del crédito">
        @for (p of pasos(); track p.estado) {
          <li [class.hecho]="p.hecho" [class.actual]="p.actual" [class.rechazo]="p.estado === 'RECHAZADO'" [attr.aria-current]="p.actual ? 'step' : null">
            <span class="marca" aria-hidden="true">
              @if (p.hecho) { <svg [appIcono]="p.estado === 'RECHAZADO' ? icono.cerrar : icono.confirmar" size="14"></svg> }
            </span>
            <span class="texto"><b>{{ p.etiqueta }}</b>@if (p.fecha) { <small>{{ p.fecha | date: 'mediumDate' }}</small> }
              @if (p.hecho && p.autor) { <small>por {{ p.autor }}</small> }</span>
          </li>
        }
      </ol>

      @if (esSolicitante(c) && puedeOperar()) {
        <app-alerta tono="info" titulo="Debe aprobarlo otra persona" id="motivo-cuatro-ojos">
          Usted registró esta solicitud, así que no puede aprobarla (tampoco un administrador): lo hace otra persona
          autorizada. Sí puede retirarla rechazándola.
        </app-alerta>
      }
      @if (!c.cumpleReglas && c.estado === 'SOLICITADO') {
        <app-alerta tono="aviso" titulo="No se puede aprobar" id="motivo-no-aprobable">
          La solicitud no cumple todas las reglas de aprobación. Revisa la evaluación y recházala con un motivo.
        </app-alerta>
      }
      @if (c.motivoRechazo) {
        <app-alerta tono="peligro" titulo="Motivo del rechazo">{{ c.motivoRechazo }}</app-alerta>
      }
      @if (pago.pendiente()) {
        <app-alerta tono="aviso" titulo="El pago quedó sin confirmar">
          Reintenta: se usa el mismo identificador y no se cobrará dos veces. Si no lo haces, el reconciliador lo completará en unos minutos.
        </app-alerta>
      }
      <app-error [error]="pago.error()" />

      <div class="rejilla kpis">
        <app-kpi etiqueta="Monto" [icono]="icono.monto">{{ c.monto | monto }}</app-kpi>
        <app-kpi etiqueta="Tasa anual" [icono]="icono.tasa" tono="info" [detalle]="'Plazo de ' + c.plazoMeses + ' meses'">{{ c.tasaAnual / 100 | percent: '1.2-2' }}</app-kpi>
        <app-kpi [etiqueta]="c.metodo === 'FRANCES' ? 'Cuota fija' : 'Cuota máxima'" [icono]="icono.vencimiento" tono="aviso"
                 [detalle]="c.metodo === 'FRANCES' ? 'Método francés' : 'Método alemán'">{{ c.cuotaMaxima | monto }}</app-kpi>
        @if (cuotas().length) {
          <app-kpi etiqueta="Capital pendiente" [icono]="icono.ahorro" tono="neutro" [detalle]="pagadas() + ' de ' + cuotas().length + ' cuotas pagadas'">
            {{ capitalPendiente() | monto }}
            <div detalle class="progreso" role="progressbar" [attr.aria-valuenow]="pagadas()" aria-valuemin="0" [attr.aria-valuemax]="cuotas().length"
                 aria-label="Cuotas pagadas"><span [style.width.%]="(pagadas() / cuotas().length) * 100"></span></div>
          </app-kpi>
        }
      </div>

      <section class="tarjeta">
        <div class="tarjeta-cabecera">
          <h2>Evaluación de reglas</h2>
          <span class="texto-suave">{{ cumplidas() }} de {{ c.evaluacion.length }} cumplidas</span>
        </div>
        <ul class="reglas">
          @for (r of c.evaluacion; track r.regla) {
            <li [class.ok]="r.cumple">
              <svg [appIcono]="r.cumple ? icono.exito : icono.error" size="18"></svg>
              <div><b>{{ nombreRegla(r.regla) }}</b><p>{{ r.detalle }}</p></div>
              <span class="sr-only">{{ r.cumple ? 'Cumple' : 'No cumple' }}</span>
            </li>
          }
        </ul>
      </section>

      <section class="tarjeta">
        <div class="tarjeta-cabecera"><h2>{{ cuotas().length ? 'Cuotas' : 'Tabla de amortización proyectada' }}</h2></div>
        @if (cuotas().length) {
          <app-tabla-amortizacion [cuotas]="cuotas()" />
        } @else {
          <app-tabla-amortizacion [cuotas]="datos.value().tabla.cuotas" [resumen]="datos.value().tabla" />
        }
      </section>

      <section class="tarjeta">
        <div class="tarjeta-cabecera"><h2>Pagos</h2></div>
        @if (datos.value().pagos.length) {
          <div class="tabla-contenedor">
            <table class="tabla">
              <thead><tr><th scope="col">Fecha</th><th scope="col" class="num">Cuota</th><th scope="col" class="num">Monto</th><th scope="col">Estado</th><th scope="col">Detalle</th><th scope="col">Registró</th></tr></thead>
              <tbody>
                @for (p of datos.value().pagos; track p.id) {
                  <tr>
                    <td>{{ p.creadoEn | date: 'short' }}</td>
                    <td class="num">{{ p.numeroCuota }}</td>
                    <td class="num">{{ p.monto | monto }}</td>
                    <td><app-chip-estado [valor]="p.estado" /></td>
                    <td class="texto-suave">{{ p.detalle || '—' }}</td>
                    <td class="texto-suave">{{ p.registradoPor || '—' }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-vacio [icono]="icono.pago" titulo="Sin pagos" mensaje="Los pagos de cuotas aparecerán aquí después del desembolso." />
        }
      </section>
    } @else if (datos.isLoading()) {
      <div class="pila" aria-busy="true" aria-label="Cargando crédito">
        <span class="esqueleto" style="width: 14rem; height: 2rem"></span>
        <section class="tarjeta"><table class="tabla"><tbody appEsqueleto [columnas]="6" [filas]="6"></tbody></table></section>
      </div>
    }
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: var(--esp-5); }
    :host > app-encabezado { margin-bottom: 0; }
    .subtitulo { color: var(--texto-suave); font-size: var(--texto-md); margin-top: var(--esp-1); }
    .kpis { --min: 13rem; }
    .pasos { list-style: none; margin: 0; padding: var(--esp-4) var(--esp-5); display: flex; gap: var(--esp-2);
      background: var(--superficie); border: 1px solid var(--borde); border-radius: var(--radio-lg); overflow-x: auto; }
    .pasos li { flex: 1; min-width: 9rem; display: flex; align-items: center; gap: var(--esp-3); position: relative; color: var(--texto-tenue); }
    .pasos li:not(:last-child)::after { content: ''; flex: 1; height: 2px; min-width: 1rem; background: var(--borde); border-radius: 2px; }
    .pasos li.hecho:not(:last-child)::after { background: var(--accion); }
    .marca { flex-shrink: 0; display: grid; place-items: center; width: 1.5rem; height: 1.5rem; border-radius: 50%;
      border: 2px solid var(--borde-fuerte); background: var(--superficie); }
    .hecho .marca { background: var(--accion); border-color: var(--accion); color: var(--accion-texto); }
    .rechazo.hecho .marca { background: var(--peligro); border-color: var(--peligro); }
    .actual .marca { box-shadow: 0 0 0 4px color-mix(in srgb, var(--accion) 20%, transparent); }
    .texto { display: flex; flex-direction: column; white-space: nowrap; font-size: var(--texto-sm); }
    .hecho .texto, .actual .texto { color: var(--texto); }
    .texto small { color: var(--texto-tenue); font-size: var(--texto-xs); }
    .reglas { list-style: none; margin: 0; padding: var(--esp-2) var(--esp-5) var(--esp-4); display: grid; gap: 0; }
    .reglas li { display: flex; gap: var(--esp-3); align-items: flex-start; padding: var(--esp-3) 0; border-bottom: 1px solid var(--borde); }
    .reglas li:last-child { border-bottom: 0; }
    .reglas svg { flex-shrink: 0; margin-top: 2px; color: var(--peligro-texto); }
    .reglas li.ok svg { color: var(--exito-texto); }
    .reglas b { font-size: var(--texto-md); } .reglas p { color: var(--texto-suave); font-size: var(--texto-sm); }
    .progreso { height: 6px; border-radius: 3px; background: var(--superficie-sutil); overflow: hidden; margin-top: var(--esp-1); }
    .progreso span { display: block; height: 100%; border-radius: 3px; background: var(--accion); transition: width var(--duracion-lenta) var(--curva); }
  `,
})
export class CreditoDetalle {
  id = input.required<string>();
  private api = inject(CreditosApi);
  private avisos = inject(Avisos);
  private confirmacion = inject(Confirmacion);
  protected icono = Icono;
  protected ocupado = signal<'aprobar' | 'rechazar' | 'desembolsar' | null>(null);
  protected pago = new Transaccion<Pago>();
  private errorAccion = signal<ErrorApi | null>(null);

  protected datos = rxResource({
    params: () => +this.id(),
    stream: ({ params: id }) => forkJoin({
      credito: this.api.obtener(id), tabla: this.api.tabla(id), cuotas: this.api.cuotas(id), pagos: this.api.pagos(id),
    }),
  });

  protected error = computed(() => this.errorAccion() ?? (this.datos.error() ? leerError(this.datos.error()) : null));
  protected cuotas = computed(() => (this.datos.hasValue() ? this.datos.value().cuotas : []));
  protected siguiente = computed(() => this.cuotas().find((c) => c.estado === 'PENDIENTE') ?? null);
  protected pagadas = computed(() => this.cuotas().filter((c) => c.estado === 'PAGADA').length);
  protected capitalPendiente = computed(() => this.cuotas().filter((c) => c.estado === 'PENDIENTE').reduce((t, c) => t + Number(c.capital), 0));
  protected cumplidas = computed(() => (this.datos.hasValue() ? this.datos.value().credito.evaluacion.filter((r) => r.cumple).length : 0));

  /** Recorrido del crédito: la rama de rechazo reemplaza a aprobación y desembolso. */
  protected pasos = computed<Paso[]>(() => {
    if (!this.datos.hasValue()) return [];
    const c = this.datos.value().credito;
    const orden: EstadoCredito[] = ['SOLICITADO', 'APROBADO', 'DESEMBOLSADO', 'CANCELADO'];
    if (c.estado === 'RECHAZADO') {
      return [
        { estado: 'SOLICITADO', etiqueta: 'Solicitado', fecha: c.fechaSolicitud, autor: c.solicitadoPor, hecho: true, actual: false },
        { estado: 'RECHAZADO', etiqueta: 'Rechazado', fecha: c.fechaResolucion, autor: c.resueltoPor, hecho: true, actual: true },
      ];
    }
    const i = orden.indexOf(c.estado);
    const fechas: Record<string, string | null> = {
      SOLICITADO: c.fechaSolicitud, APROBADO: c.fechaResolucion, DESEMBOLSADO: c.fechaDesembolso, CANCELADO: null,
    };
    const etiquetas: Record<string, string> = { SOLICITADO: 'Solicitado', APROBADO: 'Aprobado', DESEMBOLSADO: 'Desembolsado', CANCELADO: 'Pagado' };
    const autores: Record<string, string | null> = {
      SOLICITADO: c.solicitadoPor, APROBADO: c.resueltoPor, DESEMBOLSADO: c.desembolsadoPor, CANCELADO: null,
    };
    return orden.map((e, j) => ({ estado: e, etiqueta: etiquetas[e], fecha: j <= i ? fechas[e] : null, autor: autores[e] ?? null, hecho: j <= i, actual: j === i }));
  });

  protected nombreRegla = nombreRegla;

  private usuario = inject(Sesion).usuario;
  protected puedeOperar = inject(Sesion).puedeOperar;

  /** Cuatro ojos: quien solicitó el crédito no puede aprobarlo (el servidor también lo exige). */
  esSolicitante(c: Credito) {
    return c.estado === 'SOLICITADO' && !!c.solicitadoPor && c.solicitadoPor === this.usuario()?.usuario;
  }

  async aprobar(c: Credito) {
    const ok = await this.confirmacion.confirmar({
      titulo: `Aprobar crédito #${c.id}`,
      detalles: [['Monto', fmt(+c.monto)], ['Plazo', `${c.plazoMeses} meses`], ['Cuota', fmt(+c.cuotaMaxima)]],
      mensaje: 'Después de aprobarlo podrás desembolsarlo a la cuenta del socio.',
      confirmar: 'Aprobar',
    });
    if (ok) this.accion('aprobar', this.api.aprobar(c.id), 'Crédito aprobado');
  }

  async rechazar(c: Credito) {
    const motivo = await this.confirmacion.pedirMotivo({
      titulo: `Rechazar crédito #${c.id}`, mensaje: 'El socio podrá conocer el motivo. Esta decisión no se puede deshacer.',
      motivo: { etiqueta: 'Motivo del rechazo', placeholder: 'Ej. capacidad de pago insuficiente', maximo: 255 },
      confirmar: 'Rechazar', peligro: true,
    });
    if (motivo) this.accion('rechazar', this.api.rechazar(c.id, motivo), 'Crédito rechazado');
  }

  async desembolsar(c: Credito) {
    const ok = await this.confirmacion.confirmar({
      titulo: `Desembolsar crédito #${c.id}`,
      mensaje: 'Se acreditará el monto en la cuenta del socio y se generarán las cuotas. Si falla, puedes reintentar sin riesgo de duplicar.',
      detalles: [['Monto a acreditar', fmt(+c.monto)], ['Cuenta destino', String(c.cuentaId)]],
      confirmar: 'Desembolsar',
    });
    if (ok) this.accion('desembolsar', this.api.desembolsar(c.id), 'Crédito desembolsado', 'El monto ya está en la cuenta del socio.');
  }

  async pagar(c: Credito) {
    const s = this.siguiente();
    if (!s) return;
    if (!this.pago.pendiente()) {
      const ok = await this.confirmacion.confirmar({
        titulo: `Pagar cuota ${s.numero}`,
        detalles: [['Cuota', `${s.numero} de ${this.cuotas().length}`], ['Vence', new Date(s.fechaVencimiento + 'T00:00').toLocaleDateString('es-EC')],
          ['Monto a debitar', fmt(+s.total)], ['Cuenta', String(c.cuentaId)]],
        confirmar: 'Pagar',
      });
      if (!ok) return;
    }
    this.pago.ejecutar((tx) => this.api.pagar(c.id, tx), (p) => {
      if (p.estado === 'CONFIRMADO') this.avisos.exito(`Cuota ${p.numeroCuota} pagada`);
      else this.avisos.error(`Pago ${p.estado.toLowerCase()}`, p.detalle ?? undefined);
      this.datos.reload();
    }, () => this.datos.reload()); // el historial muestra el pago PENDIENTE o FALLIDO
  }

  private accion(tipo: 'aprobar' | 'rechazar' | 'desembolsar', op: Observable<unknown>, exito: string, detalle?: string) {
    this.ocupado.set(tipo);
    this.errorAccion.set(null);
    op.subscribe({
      next: () => { this.ocupado.set(null); this.avisos.exito(exito, detalle); this.datos.reload(); },
      error: (e) => { this.ocupado.set(null); this.errorAccion.set(leerError(e)); },
    });
  }
}
