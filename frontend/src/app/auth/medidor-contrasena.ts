import { Component, computed, input } from '@angular/core';
import { IconoSvg } from '../ui/icono';
import { Icono } from '../ui/iconos';
import { Politica, evaluarContrasena } from './politica-contrasena';

/** Medidor de fuerza y lista de reglas de la nueva contraseña, actualizados al escribir. */
@Component({
  selector: 'app-medidor-contrasena',
  imports: [IconoSvg],
  template: `
    <div class="barra" role="meter" aria-label="Fortaleza de la contraseña" aria-valuemin="0" aria-valuemax="4"
         [attr.aria-valuenow]="ev().fuerza" [attr.aria-valuetext]="ev().etiqueta || 'Sin contraseña'"
         [attr.data-nivel]="contrasena() ? (ev().valida ? ev().fuerza : 'no') : null">
      @for (i of segmentos; track i) { <span [class.lleno]="contrasena() && i < Math.max(1, ev().fuerza)"></span> }
    </div>
    <p class="etiqueta" aria-hidden="true">{{ ev().etiqueta }}&nbsp;</p>
    <ul class="reglas">
      @for (r of ev().reglas; track r.texto) {
        <li [class.cumple]="r.cumple">
          <svg [appIcono]="r.cumple ? icono.confirmar : icono.punto" size="14"></svg>
          {{ r.texto }}<span class="sr-only">: {{ r.cumple ? 'cumple' : 'pendiente' }}</span>
        </li>
      }
    </ul>
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: var(--esp-2); }
    .barra { display: grid; grid-template-columns: repeat(4, 1fr); gap: 4px; --color: var(--texto-tenue); }
    .barra span { height: 6px; border-radius: 3px; background: var(--superficie-sutil); transition: background var(--duracion) var(--curva); }
    .barra span.lleno { background: var(--color); }
    .barra[data-nivel='no'], .barra[data-nivel='0'] { --color: var(--peligro); }
    .barra[data-nivel='1'] { --color: var(--aviso); }
    .barra[data-nivel='2'], .barra[data-nivel='3'], .barra[data-nivel='4'] { --color: var(--exito); }
    .etiqueta { font-size: var(--texto-xs); font-weight: var(--peso-medio); color: var(--texto-suave); text-align: right; margin-top: -4px; }
    .reglas { list-style: none; margin: 0; padding: 0; display: grid; gap: 4px; font-size: var(--texto-sm); color: var(--texto-suave); }
    .reglas li { display: flex; align-items: center; gap: var(--esp-2); }
    .reglas li.cumple { color: var(--exito-texto); }
  `,
})
export class MedidorContrasena {
  contrasena = input.required<string>();
  usuario = input('');
  politica = input.required<Politica>();
  protected ev = computed(() => evaluarContrasena(this.contrasena(), this.usuario(), this.politica()));
  protected segmentos = [0, 1, 2, 3];
  protected icono = Icono;
  protected Math = Math;
}
