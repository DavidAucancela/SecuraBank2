import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { DOCUMENT } from '@angular/common';
import { Component, DestroyRef, Injectable, NgZone, computed, inject, signal } from '@angular/core';
import { Boton } from '../ui/boton';
import { IconoSvg } from '../ui/icono';
import { Icono } from '../ui/iconos';
import { Sesion } from './sesion';

/** Sin actividad durante este tiempo, la sesión se cierra. */
export const LIMITE_INACTIVIDAD_MS = 15 * 60_000;
/** Antes de cerrar se avisa con este margen para poder continuar (WCAG 2.2.1: al menos 20 s). */
export const AVISO_MS = 60_000;
const EVENTOS = ['pointerdown', 'keydown', 'wheel', 'touchstart'] as const;
/** seguir: confirmó; salir: eligió cerrar; tiempo: se agotó el aviso. */
type Respuesta = 'seguir' | 'salir' | 'tiempo';

@Component({
  imports: [Boton, IconoSvg],
  template: `
    <div class="dialogo">
      <span class="icono"><svg [appIcono]="icono.temporizador" size="22"></svg></span>
      <h2 id="inactividad-titulo">¿Sigue ahí?</h2>
      <p id="inactividad-mensaje">Por seguridad, la sesión se cerrará por inactividad.</p>
      <p class="cuenta" aria-hidden="true"><span class="num">{{ segundos() }}</span> s</p>
      <div class="pie">
        <button appBoton variante="secundario" type="button" (click)="ref.close('salir')">Cerrar sesión</button>
        <button appBoton type="button" (click)="ref.close('seguir')" data-autofocus>Seguir conectado</button>
      </div>
    </div>
  `,
  styles: `
    .dialogo { width: min(24rem, calc(100vw - 2rem)); background: var(--superficie-elevada); border: 1px solid var(--borde);
      border-radius: var(--radio-xl); box-shadow: var(--sombra-3); padding: var(--esp-6); text-align: center;
      display: flex; flex-direction: column; align-items: center; gap: var(--esp-3); }
    .icono { display: grid; place-items: center; width: 3rem; height: 3rem; border-radius: 50%;
      background: var(--aviso-suave); color: var(--aviso-texto); }
    h2 { font-size: var(--texto-xl); }
    p { color: var(--texto-suave); }
    .cuenta { font-size: var(--texto-3xl); font-weight: var(--peso-semi); color: var(--texto); }
    .pie { display: flex; gap: var(--esp-2); margin-top: var(--esp-2); }
  `,
})
export class DialogoInactividad {
  protected ref = inject<DialogRef<Respuesta>>(DialogRef);
  protected icono = Icono;
  private fin = Date.now() + AVISO_MS;
  private ahora = signal(Date.now());
  protected segundos = computed(() => Math.max(0, Math.ceil((this.fin - this.ahora()) / 1000)));

  constructor() {
    const t = setInterval(() => {
      this.ahora.set(Date.now());
      if (this.segundos() === 0) this.ref.close('tiempo');
    }, 1000);
    inject(DestroyRef).onDestroy(() => clearInterval(t));
  }
}

/**
 * Cierra la sesión tras 15 minutos sin interacción, con un aviso de 60 s para continuar.
 * Mientras el aviso está abierto, moverse no basta: hay que confirmar con el botón.
 */
@Injectable({ providedIn: 'root' })
export class Inactividad {
  private doc = inject(DOCUMENT);
  private zona = inject(NgZone);
  private dialog = inject(Dialog);
  private sesion = inject(Sesion);

  private ultima = Date.now();
  private revision?: ReturnType<typeof setInterval>;
  private aviso: DialogRef<Respuesta, DialogoInactividad> | null = null;
  private readonly registrar = () => {
    if (!this.aviso) this.ultima = Date.now();
  };

  constructor() {
    inject(DestroyRef).onDestroy(() => this.detener());
  }

  iniciar(): void {
    if (this.revision) return;
    this.ultima = Date.now();
    this.zona.runOutsideAngular(() => {
      for (const e of EVENTOS) this.doc.addEventListener(e, this.registrar, { passive: true, capture: true });
      this.revision = setInterval(() => this.revisar(), 5_000);
    });
  }

  detener(): void {
    for (const e of EVENTOS) this.doc.removeEventListener(e, this.registrar, { capture: true });
    clearInterval(this.revision);
    this.revision = undefined;
    this.aviso?.close();
    this.aviso = null;
  }

  /** Público para los tests. */
  revisar(): void {
    if (this.aviso || !this.sesion.autenticado()) return;
    if (Date.now() - this.ultima < LIMITE_INACTIVIDAD_MS - AVISO_MS) return;
    this.zona.run(() => this.avisar());
  }

  private avisar(): void {
    const aviso = this.dialog.open<Respuesta, unknown, DialogoInactividad>(DialogoInactividad, {
      role: 'alertdialog',
      ariaLabelledBy: 'inactividad-titulo',
      ariaDescribedBy: 'inactividad-mensaje',
      backdropClass: 'velo',
      panelClass: 'dialogo-panel',
      autoFocus: '[data-autofocus]',
      disableClose: true,
    });
    this.aviso = aviso;
    aviso.closed.subscribe((r) => {
      this.aviso = null;
      if (r === 'seguir') {
        this.ultima = Date.now();
        void this.sesion.renovar();
      } else {
        this.detener();
        void this.sesion.salir(r === 'salir' ? 'salida' : 'inactividad');
      }
    });
  }
}
