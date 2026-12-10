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
/** seguir: confirmó; salir: eligió cerrar; tiempo: se agotó el aviso; otra-pestana: hubo actividad en otra. */
type Respuesta = 'seguir' | 'salir' | 'tiempo' | 'otra-pestana';
export const CANAL_ACTIVIDAD = 'securabank.actividad';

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
 * La actividad cuenta en todas las pestañas: quien trabaja en una no pierde la sesión por las otras.
 */
@Injectable({ providedIn: 'root' })
export class Inactividad {
  private doc = inject(DOCUMENT);
  private zona = inject(NgZone);
  private dialog = inject(Dialog);
  private sesion = inject(Sesion);

  private ultima = Date.now();
  private difundidaEn = 0;
  private revision?: ReturnType<typeof setInterval>;
  private aviso: DialogRef<Respuesta, DialogoInactividad> | null = null;
  private canal: BroadcastChannel | null = null;

  private readonly registrar = () => {
    if (this.aviso) return;
    this.ultima = Date.now();
    // Avisar a las demás pestañas, como mucho cada 15 s
    if (this.ultima - this.difundidaEn > 15_000) {
      this.difundidaEn = this.ultima;
      try { this.canal?.postMessage('actividad'); } catch { /* canal cerrado */ }
    }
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
      if (typeof BroadcastChannel !== 'undefined') {
        this.canal = new BroadcastChannel(CANAL_ACTIVIDAD);
        this.canal.onmessage = () => this.zona.run(() => this.actividadEnOtraPestana());
      }
    });
  }

  detener(): void {
    for (const e of EVENTOS) this.doc.removeEventListener(e, this.registrar, { capture: true });
    clearInterval(this.revision);
    this.revision = undefined;
    this.canal?.close();
    this.canal = null;
    // Se cierra sin respuesta: no es una decisión del usuario, así que no dispara ninguna salida
    const aviso = this.aviso;
    this.aviso = null;
    aviso?.close();
  }

  /** Público para los tests. */
  revisar(): void {
    if (this.aviso || !this.sesion.autenticado()) return;
    if (Date.now() - this.ultima < LIMITE_INACTIVIDAD_MS - AVISO_MS) return;
    this.zona.run(() => this.avisar());
  }

  private actividadEnOtraPestana(): void {
    this.ultima = Date.now();
    this.aviso?.close('otra-pestana');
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
      if (this.aviso !== aviso) return; // cerrado por detener()
      this.aviso = null;
      if (r === 'seguir' || r === 'otra-pestana') {
        this.ultima = Date.now();
        if (r === 'seguir') {
          this.difundidaEn = 0;
          this.registrar(); // las demás pestañas también siguen
          void this.sesion.renovar();
        }
      } else if (r === 'salir' || r === 'tiempo') {
        this.detener();
        // salir() avisa a las demás pestañas
        void this.sesion.salir(r === 'salir' ? 'salida' : 'inactividad');
      }
    });
  }
}
