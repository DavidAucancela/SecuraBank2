import { NgTemplateOutlet } from '@angular/common';
import { Component, computed, inject, Injectable, signal } from '@angular/core';
import { IconoSvg } from './icono';
import { Icono } from './iconos';

type TonoAviso = 'exito' | 'peligro' | 'info' | 'aviso';

export interface Aviso {
  id: number;
  tono: TonoAviso;
  titulo: string;
  mensaje?: string;
}

/** Duración en pantalla: los errores se quedan más para dar tiempo a leerlos. */
const DURACION: Record<TonoAviso, number> = { exito: 4000, info: 5000, aviso: 7000, peligro: 9000 };

/** Avisos emergentes (toasts) para confirmar el resultado de una acción. */
@Injectable({ providedIn: 'root' })
export class Avisos {
  private siguiente = 0;
  private temporizadores = new Map<number, ReturnType<typeof setTimeout>>();
  readonly lista = signal<Aviso[]>([]);

  exito(titulo: string, mensaje?: string) { return this.mostrar('exito', titulo, mensaje); }
  error(titulo: string, mensaje?: string) { return this.mostrar('peligro', titulo, mensaje); }
  info(titulo: string, mensaje?: string) { return this.mostrar('info', titulo, mensaje); }
  aviso(titulo: string, mensaje?: string) { return this.mostrar('aviso', titulo, mensaje); }

  cerrar(id: number) {
    clearTimeout(this.temporizadores.get(id));
    this.temporizadores.delete(id);
    this.lista.update((l) => l.filter((a) => a.id !== id));
  }

  /** Mientras el puntero o el foco están sobre un aviso, no se cierra solo. */
  pausar(id: number) {
    clearTimeout(this.temporizadores.get(id));
    this.temporizadores.delete(id);
  }

  reanudar(aviso: Aviso) { this.programar(aviso.id, DURACION[aviso.tono]); }

  private mostrar(tono: TonoAviso, titulo: string, mensaje?: string): number {
    const id = ++this.siguiente;
    // Como máximo 4 a la vez: los más antiguos salen primero
    this.lista.update((l) => [...l.slice(-3), { id, tono, titulo, mensaje }]);
    this.programar(id, DURACION[tono]);
    return id;
  }

  private programar(id: number, ms: number) {
    this.temporizadores.set(id, setTimeout(() => this.cerrar(id), ms));
  }
}

const ICONOS = { exito: Icono.exito, peligro: Icono.error, info: Icono.info, aviso: Icono.aviso };

@Component({
  selector: 'app-avisos',
  imports: [IconoSvg, NgTemplateOutlet],
  template: `
    <!-- Dos regiones vivas: los errores interrumpen (assertive), el resto espera (polite) -->
    <section class="region" aria-live="polite" aria-label="Notificaciones">
      @for (a of normales(); track a.id) { <ng-container *ngTemplateOutlet="tpl; context: { $implicit: a }" /> }
    </section>
    <section class="region" aria-live="assertive" aria-label="Errores">
      @for (a of errores(); track a.id) { <ng-container *ngTemplateOutlet="tpl; context: { $implicit: a }" /> }
    </section>
    <ng-template #tpl let-a>
      <div class="aviso" [class]="'aviso ' + a.tono" (mouseenter)="avisos.pausar(a.id)" (mouseleave)="avisos.reanudar(a)"
           (focusin)="avisos.pausar(a.id)" (focusout)="avisos.reanudar(a)">
        <svg class="icono" [appIcono]="iconoDe(a)" size="18"></svg>
        <div class="texto">
          <p class="titulo">{{ a.titulo }}</p>
          @if (a.mensaje) { <p class="mensaje">{{ a.mensaje }}</p> }
        </div>
        <button type="button" class="cerrar" aria-label="Cerrar notificación" (click)="avisos.cerrar(a.id)">
          <svg [appIcono]="icono.cerrar" size="16"></svg>
        </button>
      </div>
    </ng-template>
  `,
  styles: `
    :host { position: fixed; right: var(--esp-5); bottom: var(--esp-5); z-index: 1100; display: flex; flex-direction: column;
      gap: var(--esp-2); width: min(24rem, calc(100vw - 2rem)); pointer-events: none; }
    .region { display: flex; flex-direction: column; gap: var(--esp-2); }
    .aviso { pointer-events: auto; display: flex; gap: var(--esp-3); align-items: flex-start; padding: var(--esp-3) var(--esp-3) var(--esp-3) var(--esp-4);
      background: var(--superficie-elevada); border: 1px solid var(--borde); border-left: 3px solid var(--color);
      border-radius: var(--radio); box-shadow: var(--sombra-3); animation: entrar var(--duracion-lenta) var(--curva); }
    .exito { --color: var(--exito); } .peligro { --color: var(--peligro); } .info { --color: var(--info); } .aviso.aviso { --color: var(--aviso); }
    .icono { color: var(--color); flex-shrink: 0; margin-top: 1px; }
    .texto { flex: 1; min-width: 0; }
    .titulo { font-size: var(--texto-md); font-weight: var(--peso-semi); }
    .mensaje { font-size: var(--texto-sm); color: var(--texto-suave); margin-top: 2px; }
    .cerrar { display: grid; place-items: center; width: 1.75rem; height: 1.75rem; border: 0; border-radius: var(--radio-sm);
      background: transparent; color: var(--texto-tenue); cursor: pointer; }
    .cerrar:hover { background: var(--superficie-hover); color: var(--texto); }
    @keyframes entrar { from { opacity: 0; transform: translateY(8px) scale(0.98); } }
  `,
})
export class AvisosComponent {
  protected avisos = inject(Avisos);
  protected icono = Icono;
  protected iconoDe(a: Aviso) { return ICONOS[a.tono]; }
  protected normales = computed(() => this.avisos.lista().filter((a) => a.tono !== 'peligro'));
  protected errores = computed(() => this.avisos.lista().filter((a) => a.tono === 'peligro'));
}
