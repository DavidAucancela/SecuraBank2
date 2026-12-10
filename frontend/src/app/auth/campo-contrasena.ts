import { Component, input, model, signal } from '@angular/core';
import { IconoSvg } from '../ui/icono';
import { Icono } from '../ui/iconos';

/**
 * Botón para mostrar u ocultar la contraseña, y aviso de Bloq Mayús. Va en el slot [sufijo] de app-campo,
 * junto al input: <input [type]="visible() ? 'text' : 'password'" (keyup)="caps.detectar($event)">
 */
@Component({
  selector: 'app-ver-contrasena',
  imports: [IconoSvg],
  template: `
    <button type="button" class="ver" [attr.aria-pressed]="visible()" (click)="visible.set(!visible())"
            [attr.aria-label]="visible() ? 'Ocultar contraseña' : 'Mostrar contraseña'"
            [attr.aria-controls]="control()">
      <svg [appIcono]="visible() ? icono.ocultar : icono.ver" size="18"></svg>
    </button>
  `,
  styles: `
    .ver { display: grid; place-items: center; width: 2.25rem; height: 2.25rem; border: 0; border-radius: var(--radio-sm);
      background: transparent; color: var(--texto-suave); cursor: pointer; }
    .ver:hover { background: var(--superficie-hover); color: var(--texto); }
  `,
})
export class VerContrasena {
  visible = model(false);
  /** id del input que controla. */
  control = input<string>();
  protected icono = Icono;
}

/** Detecta Bloq Mayús a partir de los eventos de teclado del campo. */
export class DetectorMayusculas {
  readonly activas = signal(false);
  detectar(e: KeyboardEvent | Event): void {
    if (e instanceof KeyboardEvent && typeof e.getModifierState === 'function') {
      this.activas.set(e.getModifierState('CapsLock'));
    }
  }
}
