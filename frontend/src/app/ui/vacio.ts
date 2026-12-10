import { Component, input } from '@angular/core';
import type { IconNode } from 'lucide';
import { IconoSvg } from './icono';
import { Icono } from './iconos';

/** Estado vacío: explica por qué no hay datos y qué hacer. */
@Component({
  selector: 'app-vacio',
  imports: [IconoSvg],
  template: `
    <span class="icono"><svg [appIcono]="icono()" size="22"></svg></span>
    <p class="titulo">{{ titulo() }}</p>
    @if (mensaje()) { <p class="mensaje">{{ mensaje() }}</p> }
    <div class="acciones"><ng-content /></div>
  `,
  styles: `
    :host { display: flex; flex-direction: column; align-items: center; text-align: center; gap: var(--esp-2);
      padding: var(--esp-10) var(--esp-6); }
    .icono { display: grid; place-items: center; width: 3rem; height: 3rem; border-radius: 50%;
      background: var(--superficie-sutil); color: var(--texto-tenue); margin-bottom: var(--esp-1); }
    .titulo { font-weight: var(--peso-semi); }
    .mensaje { color: var(--texto-suave); font-size: var(--texto-md); max-width: 28rem; }
    .acciones { margin-top: var(--esp-2); }
    .acciones:empty { display: none; }
  `,
})
export class Vacio {
  titulo = input.required<string>();
  mensaje = input<string>();
  icono = input<IconNode>(Icono.documento);
}
