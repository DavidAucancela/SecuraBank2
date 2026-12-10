import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { IconoSvg } from './icono';
import { Icono } from './iconos';

/**
 * Encabezado de página: enlace de vuelta, título, subtítulo y acciones.
 * <app-encabezado titulo="Socios" subtitulo="..." [volver]="['/socios']">
 *   <app-chip-estado titulo-extra valor="ACTIVO" />
 *   <button appBoton acciones>Nuevo</button>
 * </app-encabezado>
 */
@Component({
  selector: 'app-encabezado',
  imports: [RouterLink, IconoSvg],
  template: `
    @if (volver(); as v) {
      <a class="volver" [routerLink]="v"><svg [appIcono]="icono.volver" size="16"></svg>{{ textoVolver() }}</a>
    }
    <div class="fila-principal">
      <div class="textos">
        <div class="titulo-linea">
          <h1>{{ titulo() }}</h1>
          <ng-content select="[titulo-extra]" />
        </div>
        @if (subtitulo()) { <p class="subtitulo">{{ subtitulo() }}</p> }
        <ng-content select="[subtitulo]" />
      </div>
      <div class="acciones"><ng-content select="[acciones]" /></div>
    </div>
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: var(--esp-2); margin-bottom: var(--esp-6); }
    .volver { display: inline-flex; align-items: center; gap: var(--esp-1); width: fit-content; color: var(--texto-suave);
      font-size: var(--texto-sm); font-weight: var(--peso-medio); text-decoration: none; }
    .volver:hover { color: var(--texto); }
    .fila-principal { display: flex; align-items: flex-end; justify-content: space-between; gap: var(--esp-4); flex-wrap: wrap; }
    .titulo-linea { display: flex; align-items: center; gap: var(--esp-3); flex-wrap: wrap; }
    .subtitulo { margin-top: var(--esp-1); color: var(--texto-suave); font-size: var(--texto-md); }
    .acciones { display: flex; gap: var(--esp-2); flex-wrap: wrap; }
    .acciones:empty { display: none; }
  `,
})
export class Encabezado {
  titulo = input.required<string>();
  subtitulo = input<string>();
  volver = input<unknown[] | string>();
  textoVolver = input('Volver');
  protected icono = Icono;
}
