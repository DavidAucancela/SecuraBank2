import { Component, computed, input } from '@angular/core';
import { IconoSvg } from './icono';
import { ErrorApi } from '../core/errores';
import { Icono } from './iconos';

type TonoAlerta = 'peligro' | 'aviso' | 'info' | 'exito';
const ICONOS = { peligro: Icono.error, aviso: Icono.aviso, info: Icono.info, exito: Icono.exito };

/** Mensaje en línea dentro de la página (no emergente). */
@Component({
  selector: 'app-alerta',
  imports: [IconoSvg],
  template: `
    <svg [appIcono]="icono()" size="18"></svg>
    <div class="contenido">
      @if (titulo()) { <p class="titulo">{{ titulo() }}</p> }
      <ng-content />
    </div>
    <ng-content select="[acciones]" />
  `,
  host: { '[class]': 'tono()', '[attr.role]': "tono() === 'peligro' ? 'alert' : 'status'" },
  styles: `
    :host { display: flex; gap: var(--esp-3); align-items: flex-start; padding: var(--esp-3) var(--esp-4);
      border-radius: var(--radio); border: 1px solid color-mix(in srgb, var(--color) 25%, transparent);
      background: var(--fondo-alerta); color: var(--color); font-size: var(--texto-md); }
    svg { flex-shrink: 0; margin-top: 2px; }
    .contenido { flex: 1; display: flex; flex-direction: column; gap: 2px; min-width: 0; }
    .titulo { font-weight: var(--peso-semi); }
    :host(.peligro) { --fondo-alerta: var(--peligro-suave); --color: var(--peligro-texto); }
    :host(.aviso) { --fondo-alerta: var(--aviso-suave); --color: var(--aviso-texto); }
    :host(.info) { --fondo-alerta: var(--info-suave); --color: var(--info-texto); }
    :host(.exito) { --fondo-alerta: var(--exito-suave); --color: var(--exito-texto); }
    :host ::ng-deep ul { margin: var(--esp-1) 0 0; padding-left: var(--esp-5); }
  `,
})
export class Alerta {
  tono = input<TonoAlerta>('info');
  titulo = input<string>();
  protected icono = computed(() => ICONOS[this.tono()]);
}

/** Error de la API (ProblemDetail) con sus errores por campo. No muestra nada si no hay error. */
@Component({
  selector: 'app-error',
  imports: [Alerta],
  template: `
    @if (error(); as e) {
      <app-alerta tono="peligro" [titulo]="e.mensaje">
        @if (campos().length) {
          <ul>@for (c of campos(); track c[0]) { <li><b>{{ c[0] }}</b>: {{ c[1] }}</li> }</ul>
        }
      </app-alerta>
    }
  `,
  host: { '[style.display]': "error() ? 'block' : 'none'" },
})
export class ErrorComponent {
  error = input<ErrorApi | null>(null);
  /** Oculta los errores por campo cuando el formulario ya los muestra junto a cada campo. */
  sinCampos = input(false);
  protected campos = computed(() => (this.sinCampos() ? [] : Object.entries(this.error()?.campos ?? {})));
}
