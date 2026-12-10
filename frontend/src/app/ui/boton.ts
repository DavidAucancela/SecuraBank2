import { booleanAttribute, computed, DestroyRef, Directive, ElementRef, inject, input } from '@angular/core';

export type VarianteBoton = 'primario' | 'secundario' | 'fantasma' | 'peligro' | 'peligro-suave';

/**
 * Botón del sistema de diseño sobre el elemento nativo (conserva su semántica y accesibilidad).
 * <button appBoton variante="secundario" tamano="sm" [cargando]="guardando()" [disabled]="!valido()">Guardar</button>
 *
 * `disabled` es un input de la directiva: se combina con `cargando` en un solo estado. Mientras carga queda
 * deshabilitado y anuncia aria-busy. En un enlace (<a appBoton>) se deshabilita con aria-disabled y se anula el clic.
 */
@Directive({
  selector: 'button[appBoton], a[appBoton]',
  host: {
    class: 'boton',
    '[class.secundario]': "variante() === 'secundario'",
    '[class.fantasma]': "variante() === 'fantasma'",
    '[class.peligro]': "variante() === 'peligro'",
    '[class.peligro-suave]': "variante() === 'peligro-suave'",
    '[class.sm]': "tamano() === 'sm'",
    '[class.lg]': "tamano() === 'lg'",
    '[class.icono]': 'soloIcono()',
    '[class.bloque]': 'bloque()',
    '[class.cargando]': 'cargando()',
    '[attr.aria-busy]': 'cargando() || null',
    '[attr.disabled]': 'esBoton && inactivo() ? "" : null',
    '[attr.aria-disabled]': '!esBoton && inactivo() ? "true" : null',
    '[attr.tabindex]': '!esBoton && inactivo() ? -1 : null',
  },
})
export class Boton {
  variante = input<VarianteBoton>('primario');
  tamano = input<'sm' | 'md' | 'lg'>('md');
  cargando = input(false, { transform: booleanAttribute });
  disabled = input(false, { transform: booleanAttribute });
  soloIcono = input(false, { transform: booleanAttribute });
  bloque = input(false, { transform: booleanAttribute });

  private readonly el = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  protected readonly esBoton = this.el.tagName === 'BUTTON';
  readonly inactivo = computed(() => this.disabled() || this.cargando());

  constructor() {
    // En fase de captura: corre antes que los (click) de la plantilla, que se registran primero
    const anular = (e: Event) => {
      if (this.inactivo()) {
        e.preventDefault();
        e.stopImmediatePropagation();
      }
    };
    this.el.addEventListener('click', anular, { capture: true });
    inject(DestroyRef).onDestroy(() => this.el.removeEventListener('click', anular, { capture: true }));
  }
}
