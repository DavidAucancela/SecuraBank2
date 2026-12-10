import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { IconoSvg } from '../ui/icono';
import { forkJoin, map, Observable } from 'rxjs';
import { Sesion } from '../auth/sesion';
import { CreditosApi, CuentasApi, SociosApi } from '../core/api';
import { ErrorApi, leerError } from '../core/errores';
import {
  Avisos, Boton, ChipEstado, Confirmacion, Encabezado, ErrorComponent, Esqueleto, Icono, Kpi, MontoPipe, Vacio,
} from '../ui';

@Component({
  imports: [RouterLink, DatePipe, IconoSvg, Boton, ChipEstado, Encabezado, ErrorComponent, Esqueleto, Kpi, MontoPipe, Vacio],
  template: `
    <app-error [error]="error()" />
    @if (datos.hasValue()) {
      @let s = datos.value().socio;
      <app-encabezado [titulo]="s.apellidos + ' ' + s.nombres" [volver]="['/socios']" textoVolver="Socios">
        <app-chip-estado titulo-extra [valor]="s.estado" />
        <p subtitulo class="subtitulo">Cédula <span class="mono">{{ s.cedula }}</span> · Socio desde {{ s.fechaIngreso | date: 'longDate' }}</p>
        @if (puedeOperar()) {
          <a appBoton acciones variante="secundario" [routerLink]="['/socios', s.id, 'editar']">
            <svg [appIcono]="icono.editar" size="16"></svg>Editar
          </a>
        }
        <!-- Inactivar y activar son de ADMIN; el servidor también lo exige -->
        @if (esAdmin() && s.estado === 'ACTIVO') {
          <button appBoton acciones variante="peligro-suave" type="button" [cargando]="ocupado()" (click)="inactivar()">
            <svg [appIcono]="icono.inactivar" size="16"></svg>Inactivar
          </button>
        }
        @if (esAdmin() && s.estado === 'INACTIVO') {
          <button appBoton acciones type="button" [cargando]="ocupado()" (click)="activar()">
            <svg [appIcono]="icono.activar" size="16"></svg>Activar
          </button>
        }
      </app-encabezado>

      <div class="rejilla kpis">
        <app-kpi etiqueta="Ahorro total" [icono]="icono.ahorro" detalle="Suma de cuentas activas">{{ ahorroTotal() | monto }}</app-kpi>
        <app-kpi etiqueta="Cuentas activas" [icono]="icono.cuenta" tono="info">{{ cuentasActivas() }}</app-kpi>
        <app-kpi etiqueta="Créditos vigentes" [icono]="icono.credito" tono="aviso" [detalle]="enTramite() + ' en trámite'">{{ vigentes() }}</app-kpi>
        <app-kpi etiqueta="Ingresos mensuales" [icono]="icono.tendencia" tono="neutro">{{ s.ingresosMensuales | monto }}</app-kpi>
      </div>

      <section class="tarjeta">
        <div class="tarjeta-cabecera"><h2>Datos personales</h2></div>
        <dl class="tarjeta-cuerpo ficha">
          <div><dt>Email</dt><dd>{{ s.email || '—' }}</dd></div>
          <div><dt>Teléfono</dt><dd class="mono">{{ s.telefono || '—' }}</dd></div>
          <div><dt>Fecha de ingreso</dt><dd>{{ s.fechaIngreso | date: 'longDate' }}</dd></div>
          <div><dt>Estado</dt><dd>{{ s.estado === 'ACTIVO' ? 'Activo' : 'Inactivo' }}</dd></div>
          <div><dt>Registrado por</dt><dd>{{ s.creadoPor || '—' }}</dd></div>
          @if (s.modificadoPor && s.modificadoPor !== s.creadoPor) { <div><dt>Última modificación</dt><dd>{{ s.modificadoPor }}</dd></div> }
        </dl>
      </section>

      <section class="tarjeta">
        <div class="tarjeta-cabecera">
          <h2>Cuentas de ahorro</h2>
          @if (s.estado === 'ACTIVO' && puedeOperar()) {
            <button appBoton variante="secundario" tamano="sm" type="button" [cargando]="abriendo()" (click)="abrirCuenta()">
              <svg [appIcono]="icono.agregar" size="16"></svg>Abrir cuenta
            </button>
          }
        </div>
        @if (datos.value().cuentas.length) {
          <div class="tabla-contenedor">
            <table class="tabla">
              <thead><tr><th scope="col">Número</th><th scope="col">Apertura</th><th scope="col" class="num">Saldo</th><th scope="col">Estado</th></tr></thead>
              <tbody>
                @for (c of datos.value().cuentas; track c.id) {
                  <tr>
                    <td><a class="mono" [routerLink]="['/cuentas', c.id]">{{ c.numeroCuenta }}</a></td>
                    <td>{{ c.fechaApertura | date: 'mediumDate' }}</td>
                    <td class="num">{{ c.saldo | monto }}</td>
                    <td><app-chip-estado [valor]="c.estado" /></td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-vacio [icono]="icono.cuenta" titulo="Sin cuentas de ahorro" mensaje="Abre una cuenta para registrar depósitos y recibir desembolsos." />
        }
      </section>

      <section class="tarjeta">
        <div class="tarjeta-cabecera">
          <h2>Créditos</h2>
          @if (s.estado === 'ACTIVO') {
            <a appBoton variante="secundario" tamano="sm" routerLink="/creditos/nuevo" [queryParams]="{ socioId: s.id }">
              <svg [appIcono]="icono.agregar" size="16"></svg>Solicitar crédito
            </a>
          }
        </div>
        @if (datos.value().creditos.length) {
          <div class="tabla-contenedor">
            <table class="tabla">
              <thead><tr><th scope="col">Crédito</th><th scope="col">Producto</th><th scope="col" class="num">Monto</th><th scope="col" class="num">Plazo</th><th scope="col">Estado</th></tr></thead>
              <tbody>
                @for (c of datos.value().creditos; track c.id) {
                  <tr>
                    <td><a [routerLink]="['/creditos', c.id]">#{{ c.id }}</a></td>
                    <td>{{ c.producto }}</td>
                    <td class="num">{{ c.monto | monto }}</td>
                    <td class="num">{{ c.plazoMeses }} meses</td>
                    <td><app-chip-estado [valor]="c.estado" /></td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-vacio [icono]="icono.credito" titulo="Sin créditos" mensaje="Las solicitudes de crédito del socio aparecerán aquí." />
        }
      </section>
    } @else if (datos.isLoading()) {
      <div class="pila" aria-busy="true" aria-label="Cargando socio">
        <span class="esqueleto" style="width: 16rem; height: 2rem"></span>
        <div class="rejilla kpis">@for (i of [1, 2, 3, 4]; track i) { <div class="tarjeta" style="height: 7rem"></div> }</div>
        <section class="tarjeta"><table class="tabla"><tbody appEsqueleto [columnas]="4" [filas]="3"></tbody></table></section>
      </div>
    }
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: var(--esp-6); }
    :host > app-encabezado { margin-bottom: 0; }
    .subtitulo { color: var(--texto-suave); font-size: var(--texto-md); margin-top: var(--esp-1); }
    .kpis { --min: 13rem; }
  `,
})
export class SocioDetalle {
  id = input.required<string>();
  private socios = inject(SociosApi);
  protected esAdmin = inject(Sesion).esAdmin;
  protected puedeOperar = inject(Sesion).puedeOperar;
  private cuentasApi = inject(CuentasApi);
  private creditosApi = inject(CreditosApi);
  private confirmacion = inject(Confirmacion);
  private avisos = inject(Avisos);
  protected icono = Icono;
  protected ocupado = signal(false);
  protected abriendo = signal(false);
  private errorAccion = signal<ErrorApi | null>(null);

  protected datos = rxResource({
    params: () => +this.id(),
    stream: ({ params: id }) => forkJoin({
      socio: this.socios.obtener(id),
      cuentas: this.cuentasApi.porSocio(id),
      creditos: this.creditosApi.listar(0, id).pipe(map((p) => p.content)),
    }),
  });

  protected error = computed(() => this.errorAccion() ?? (this.datos.error() ? leerError(this.datos.error()) : null));
  private cuentas = computed(() => (this.datos.hasValue() ? this.datos.value().cuentas : []));
  private creditos = computed(() => (this.datos.hasValue() ? this.datos.value().creditos : []));
  protected ahorroTotal = computed(() => this.cuentas().filter((c) => c.estado === 'ACTIVA').reduce((t, c) => t + Number(c.saldo), 0));
  protected cuentasActivas = computed(() => this.cuentas().filter((c) => c.estado === 'ACTIVA').length);
  protected vigentes = computed(() => this.creditos().filter((c) => c.estado === 'DESEMBOLSADO').length);
  protected enTramite = computed(() => this.creditos().filter((c) => c.estado === 'SOLICITADO' || c.estado === 'APROBADO').length);

  async inactivar() {
    const s = this.datos.value()?.socio;
    if (!s) return;
    const ok = await this.confirmacion.confirmar({
      titulo: 'Inactivar socio',
      mensaje: `${s.nombres} ${s.apellidos} no podrá abrir cuentas ni solicitar créditos hasta que se active de nuevo.`,
      confirmar: 'Inactivar', peligro: true,
    });
    if (ok) this.ejecutar(this.socios.inactivar(s.id), 'Socio inactivado');
  }

  activar() {
    const s = this.datos.value()?.socio;
    if (s) this.ejecutar(this.socios.activar(s.id), 'Socio activado');
  }

  abrirCuenta() {
    this.abriendo.set(true);
    this.errorAccion.set(null);
    this.cuentasApi.abrir(+this.id()).subscribe({
      next: (c) => { this.abriendo.set(false); this.avisos.exito('Cuenta abierta', `Número ${c.numeroCuenta}`); this.datos.reload(); },
      error: (e) => { this.abriendo.set(false); this.errorAccion.set(leerError(e)); },
    });
  }

  private ejecutar(op: Observable<unknown>, mensaje: string) {
    this.ocupado.set(true);
    this.errorAccion.set(null);
    op.subscribe({
      next: () => { this.ocupado.set(false); this.avisos.exito(mensaje); this.datos.reload(); },
      error: (e) => { this.ocupado.set(false); this.errorAccion.set(leerError(e)); },
    });
  }
}
