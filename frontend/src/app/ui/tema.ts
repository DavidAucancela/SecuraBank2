import { DOCUMENT } from '@angular/common';
import { computed, effect, inject, Injectable, signal } from '@angular/core';

export type PreferenciaTema = 'claro' | 'oscuro' | 'sistema';
const CLAVE = 'securabank.tema';

/**
 * Tema de color. "sistema" sigue la preferencia del sistema operativo y reacciona si cambia.
 * Se aplica con data-tema en <html>; los tokens semánticos hacen el resto.
 */
@Injectable({ providedIn: 'root' })
export class Tema {
  private doc = inject(DOCUMENT);
  private consulta = this.doc.defaultView?.matchMedia?.('(prefers-color-scheme: dark)');
  private sistemaOscuro = signal(this.consulta?.matches ?? false);

  readonly preferencia = signal<PreferenciaTema>(this.leer());
  readonly efectivo = computed<'claro' | 'oscuro'>(() => {
    const p = this.preferencia();
    return p === 'sistema' ? (this.sistemaOscuro() ? 'oscuro' : 'claro') : p;
  });

  constructor() {
    this.consulta?.addEventListener?.('change', (e) => this.sistemaOscuro.set(e.matches));
    effect(() => {
      const p = this.preferencia();
      const raiz = this.doc.documentElement;
      if (p === 'sistema') raiz.removeAttribute('data-tema');
      else raiz.setAttribute('data-tema', p);
      try { this.doc.defaultView?.localStorage.setItem(CLAVE, p); } catch { /* modo privado */ }
    });
  }

  usar(p: PreferenciaTema) { this.preferencia.set(p); }

  private leer(): PreferenciaTema {
    try {
      const v = this.doc.defaultView?.localStorage.getItem(CLAVE);
      return v === 'claro' || v === 'oscuro' || v === 'sistema' ? v : 'sistema';
    } catch { return 'sistema'; }
  }
}
