import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { AccesosApi } from '../auth/auth-api';
import { TipoEvento } from '../auth/modelos';
import { leerError } from '../core/errores';
import { ChipEstado, Encabezado, ErrorComponent, Esqueleto, Icono, IconoSvg, Paginador, Vacio } from '../ui';
import type { Tono } from '../ui/chip-estado';

/** Etiqueta y tono de cada evento; los de seguridad van en rojo para que salten a la vista. */
export const EVENTOS: Record<TipoEvento, [string, Tono]> = {
  INGRESO_EXITOSO: ['Ingreso', 'exito'],
  INGRESO_FALLIDO: ['Ingreso fallido', 'aviso'],
  CUENTA_BLOQUEADA: ['Cuenta bloqueada', 'peligro'],
  INGRESO_RECHAZADO_POR_BLOQUEO: ['Ingreso con cuenta bloqueada', 'peligro'],
  SESION_CERRADA: ['Sesión cerrada', 'neutro'],
  SESION_REUTILIZADA: ['Sesión reutilizada (posible robo)', 'peligro'],
  CONTRASENA_CAMBIADA: ['Contraseña cambiada', 'info'],
  CONTRASENA_RESTABLECIDA: ['Contraseña restablecida', 'info'],
  USUARIO_CREADO: ['Usuario creado', 'accion'],
  USUARIO_ACTUALIZADO: ['Usuario actualizado', 'accion'],
  USUARIO_DESBLOQUEADO: ['Usuario desbloqueado', 'accion'],
  USUARIO_INACTIVADO: ['Usuario inactivado', 'neutro'],
  USUARIO_ACTIVADO: ['Usuario activado', 'accion'],
  CLIENTE_RECHAZADO: ['Servicio rechazado', 'peligro'],
};

@Component({
  imports: [FormsModule, DatePipe, IconoSvg, ChipEstado, Encabezado, ErrorComponent, Esqueleto, Paginador, Vacio],
  template: `
    <app-encabezado titulo="Bitácora de accesos"
                    subtitulo="Ingresos, bloqueos, cambios de contraseña y administración de usuarios, del más reciente al más antiguo." />

    <section class="tarjeta">
      <form class="filtros" role="search" (ngSubmit)="aplicar()">
        <div class="buscador">
          <svg [appIcono]="icono.buscar" size="16"></svg>
          <input class="control" name="usuario" [(ngModel)]="usuario" placeholder="Usuario exacto y Enter"
                 autocapitalize="none" spellcheck="false" aria-label="Filtrar por usuario" />
        </div>
        <select class="control tipo" name="tipo" [(ngModel)]="tipo" (ngModelChange)="aplicar()" aria-label="Filtrar por tipo de evento">
          <option value="">Todos los eventos</option>
          @for (t of tipos; track t[0]) { <option [value]="t[0]">{{ t[1][0] }}</option> }
        </select>
        @if (filtrado()) {
          <button type="button" class="limpiar" (click)="limpiar()">Quitar filtros</button>
        }
      </form>

      @if (error(); as e) { <div class="relleno"><app-error [error]="e" /></div> }

      <div class="tabla-contenedor">
        <table class="tabla">
          <caption class="sr-only">Eventos de acceso</caption>
          <thead>
            <tr>
              <th scope="col">Fecha</th><th scope="col">Evento</th><th scope="col">Usuario</th>
              <th scope="col">Realizado por</th><th scope="col">IP</th><th scope="col">Detalle</th>
            </tr>
          </thead>
          @if (eventos.hasValue()) {
            <tbody>
              @for (e of eventos.value().content; track e.id) {
                <tr>
                  <td class="fecha">{{ e.fecha | date: 'medium' }}</td>
                  <td><app-chip-estado [valor]="e.tipo" [tono]="etiquetas[e.tipo][1]" [etiqueta]="etiquetas[e.tipo][0]" /></td>
                  <td class="mono">{{ e.usuario ?? '—' }}</td>
                  <td class="mono">{{ e.actor ?? '—' }}</td>
                  <td class="mono">{{ e.ip ?? '—' }}</td>
                  <td class="detalle" [attr.title]="e.detalle">{{ resumir(e.detalle) }}</td>
                </tr>
              }
            </tbody>
          } @else if (eventos.isLoading()) {
            <tbody appEsqueleto [columnas]="6"></tbody>
          }
        </table>
        @if (eventos.hasValue() && !eventos.value().content.length) {
          <app-vacio [icono]="icono.auditoria" titulo="Sin eventos con estos filtros" />
        }
      </div>
      @if (eventos.hasValue()) {
        <app-paginador [pagina]="eventos.value().page.number" [paginas]="eventos.value().page.totalPages"
                       [total]="eventos.value().page.totalElements" [tamano]="eventos.value().page.size" (cambio)="pagina.set($event)" />
      }
    </section>
  `,
  styles: `
    .relleno { padding: var(--esp-4) var(--esp-4) 0; }
    .tipo { width: auto; min-width: 14rem; }
    .limpiar { border: 0; background: none; color: var(--accion); font-weight: var(--peso-medio); cursor: pointer; }
    .fecha { white-space: nowrap; }
    .detalle { max-width: 20rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
      color: var(--texto-suave); font-size: var(--texto-sm); }
  `,
})
export class Accesos {
  private api = inject(AccesosApi);
  protected icono = Icono;
  protected etiquetas = EVENTOS;
  protected tipos = Object.entries(EVENTOS) as [TipoEvento, [string, Tono]][];

  protected usuario = '';
  protected tipo: TipoEvento | '' = '';
  private filtros = signal<{ usuario: string; tipo: TipoEvento | '' }>({ usuario: '', tipo: '' });
  protected pagina = signal(0);
  protected filtrado = computed(() => !!this.filtros().usuario || !!this.filtros().tipo);

  protected eventos = rxResource({
    params: () => ({ pagina: this.pagina(), ...this.filtros() }),
    stream: ({ params }) => this.api.listar(params.pagina, params.usuario, params.tipo),
  });
  protected error = computed(() => (this.eventos.error() ? leerError(this.eventos.error()) : null));

  resumir(detalle: string | null) {
    return detalle ? resumirAgente(detalle) : '';
  }

  aplicar() {
    this.filtros.set({ usuario: this.usuario.trim().toLowerCase(), tipo: this.tipo });
    this.pagina.set(0);
  }

  limpiar() {
    this.usuario = '';
    this.tipo = '';
    this.aplicar();
  }
}

/**
 * En los ingresos, el detalle es el User-Agent del navegador: se muestra resumido (navegador y sistema)
 * y el texto completo queda en el title de la celda. Cualquier otro detalle se devuelve tal cual.
 */
export function resumirAgente(texto: string): string {
  if (!/^[\w.-]+\/\d/.test(texto)) return texto;
  const version = (re: RegExp) => texto.match(re)?.[1]?.split('.')[0] ?? '';
  const navegador =
    /Edg\//.test(texto) ? `Edge ${version(/Edg\/([\d.]+)/)}`
    : /OPR\//.test(texto) ? `Opera ${version(/OPR\/([\d.]+)/)}`
    : /Firefox\//.test(texto) ? `Firefox ${version(/Firefox\/([\d.]+)/)}`
    : /Chrome\//.test(texto) ? `Chrome ${version(/Chrome\/([\d.]+)/)}`
    : /Version\/.*Safari\//.test(texto) ? `Safari ${version(/Version\/([\d.]+)/)}`
    : texto.split(' ')[0]!.replace('/', ' ');
  const sistema =
    /Windows/.test(texto) ? 'Windows'
    : /iPhone|iPad/.test(texto) ? 'iOS'
    : /Android/.test(texto) ? 'Android'
    : /Mac OS X/.test(texto) ? 'macOS'
    : /Linux/.test(texto) ? 'Linux'
    : '';
  return sistema ? `${navegador} · ${sistema}` : navegador;
}
