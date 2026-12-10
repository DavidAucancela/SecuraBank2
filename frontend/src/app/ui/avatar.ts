import { Component, computed, input } from '@angular/core';

/** Iniciales con un tono estable por nombre: la misma persona siempre tiene el mismo color. */
@Component({
  selector: 'app-avatar',
  template: `{{ iniciales() }}`,
  host: {
    'aria-hidden': 'true',
    '[style.--tono]': 'tono()',
    '[class.lg]': "tamano() === 'lg'",
  },
  styles: `
    :host { --l: 92%; --l-texto: 32%; flex-shrink: 0; display: inline-grid; place-items: center; width: 2rem; height: 2rem;
      border-radius: 50%; font-size: var(--texto-xs); font-weight: var(--peso-semi); letter-spacing: 0.02em;
      background: hsl(var(--tono) 45% var(--l)); color: hsl(var(--tono) 55% var(--l-texto)); }
    :host(.lg) { width: 3.25rem; height: 3.25rem; font-size: var(--texto-lg); }
    :host-context([data-tema='oscuro']) { --l: 24%; --l-texto: 82%; }
    @media (prefers-color-scheme: dark) { :host-context(html:not([data-tema='claro'])) { --l: 24%; --l-texto: 82%; } }
  `,
})
export class Avatar {
  nombre = input.required<string>();
  tamano = input<'md' | 'lg'>('md');
  protected iniciales = computed(() =>
    this.nombre().split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0]!.toUpperCase()).join(''));
  protected tono = computed(() => {
    let h = 0;
    for (const c of this.nombre()) h = (h * 31 + c.charCodeAt(0)) % 360;
    return String(h);
  });
}
