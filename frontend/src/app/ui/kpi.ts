import { Component, input } from '@angular/core';
import type { IconNode } from 'lucide';
import { IconoSvg } from './icono';
import { Tono } from './chip-estado';

/** Indicador: etiqueta, valor destacado y detalle. El valor se proyecta para poder formatearlo con pipes. */
@Component({
  selector: 'app-kpi',
  imports: [IconoSvg],
  template: `
    <div class="cabecera">
      <span class="etiqueta">{{ etiqueta() }}</span>
      @if (icono(); as i) { <span class="icono" [class]="'icono ' + tono()"><svg [appIcono]="i" size="18"></svg></span> }
    </div>
    <div class="valor"><ng-content /></div>
    @if (detalle()) { <p class="detalle">{{ detalle() }}</p> }
    <ng-content select="[detalle]" />
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: var(--esp-2); padding: var(--esp-5); background: var(--superficie);
      border: 1px solid var(--borde); border-radius: var(--radio-lg); box-shadow: var(--sombra-1); min-width: 0; }
    .cabecera { display: flex; align-items: center; justify-content: space-between; gap: var(--esp-2); }
    .etiqueta { color: var(--texto-suave); font-size: var(--texto-sm); font-weight: var(--peso-medio); }
    .icono { display: grid; place-items: center; width: 2rem; height: 2rem; border-radius: var(--radio); }
    .icono.accion { background: var(--accion-suave); color: var(--accion-suave-texto); }
    .icono.exito { background: var(--exito-suave); color: var(--exito-texto); }
    .icono.aviso { background: var(--aviso-suave); color: var(--aviso-texto); }
    .icono.peligro { background: var(--peligro-suave); color: var(--peligro-texto); }
    .icono.info { background: var(--info-suave); color: var(--info-texto); }
    .icono.neutro { background: var(--superficie-sutil); color: var(--texto-suave); }
    .valor { font-size: var(--texto-2xl); font-weight: var(--peso-semi); letter-spacing: -0.02em; line-height: 1.1;
      font-variant-numeric: tabular-nums; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .detalle { color: var(--texto-tenue); font-size: var(--texto-sm); }
  `,
})
export class Kpi {
  etiqueta = input.required<string>();
  detalle = input<string>();
  icono = input<IconNode>();
  tono = input<Tono>('accion');
}
