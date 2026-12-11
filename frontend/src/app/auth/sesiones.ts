import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { firstValueFrom } from 'rxjs';
import { leerError } from '../core/errores';
import { Avisos, Boton, ChipEstado, Confirmacion, Encabezado, ErrorComponent, Icono, IconoSvg, Vacio } from '../ui';
import { resumirAgente } from './agente';
import { CuentaApi } from './auth-api';
import { SesionAbierta } from './modelos';

/** Equipos donde el usuario tiene la sesión abierta; puede cerrar los que no reconozca. */
@Component({
  imports: [DatePipe, IconoSvg, Boton, ChipEstado, Encabezado, ErrorComponent, Vacio],
  template: `
    <app-encabezado titulo="Sesiones abiertas"
                    subtitulo="Equipos y navegadores donde su usuario tiene la sesión iniciada. Si no reconoce alguno, ciérrelo y cambie su contraseña.">
      @if (otras().length > 0) {
        <button appBoton acciones variante="peligro-suave" type="button" [cargando]="ocupado()" (click)="cerrarOtras()">
          <svg [appIcono]="icono.salir" size="16"></svg>Cerrar las demás
        </button>
      }
    </app-encabezado>

    @if (error(); as e) { <app-error [error]="e" /> }

    <section class="tarjeta">
      @if (sesiones.hasValue()) {
        <ul class="lista" aria-label="Sesiones">
          @for (s of sesiones.value(); track s.id) {
            <li class="sesion" [class.actual]="s.actual">
              <span class="icono-equipo"><svg [appIcono]="esMovil(s) ? icono.movil : icono.computador" size="20"></svg></span>
              <div class="datos">
                <p class="equipo">
                  {{ equipo(s) }}
                  @if (s.actual) { <app-chip-estado valor="ACTUAL" tono="accion" etiqueta="Este equipo" /> }
                </p>
                <p class="detalle">
                  @if (s.ip) { <span class="mono">{{ s.ip }}</span> · }
                  Iniciada {{ s.iniciada | date: 'medium' }} · Última actividad {{ s.ultimaActividad | date: 'shortTime' }}
                </p>
              </div>
              @if (!s.actual) {
                <button appBoton variante="secundario" tamano="sm" type="button" [cargando]="cerrando() === s.id"
                        (click)="cerrar(s)" [attr.aria-label]="'Cerrar la sesión de ' + equipo(s)">Cerrar</button>
              }
            </li>
          }
        </ul>
        @if (!sesiones.value().length) {
          <app-vacio [icono]="icono.seguridad" titulo="No hay sesiones abiertas" />
        }
      } @else if (sesiones.isLoading()) {
        <p class="cargando">Cargando sesiones…</p>
      }
      <p class="nota">
        <svg [appIcono]="icono.info" size="14"></svg>
        Al cerrar una sesión, ese equipo ya no puede renovarla: queda fuera en menos de 10 minutos.
      </p>
    </section>
  `,
  styles: `
    .lista { list-style: none; margin: 0; padding: 0; }
    .sesion { display: flex; align-items: center; gap: var(--esp-4); padding: var(--esp-4) var(--esp-5); border-bottom: 1px solid var(--borde); }
    .sesion.actual { background: color-mix(in srgb, var(--accion-suave) 45%, transparent); }
    .icono-equipo { flex-shrink: 0; display: grid; place-items: center; width: 2.5rem; height: 2.5rem; border-radius: var(--radio);
      background: var(--superficie-sutil); color: var(--texto-suave); }
    .datos { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 2px; }
    .equipo { display: flex; align-items: center; gap: var(--esp-2); flex-wrap: wrap; font-weight: var(--peso-semi); }
    .detalle { color: var(--texto-suave); font-size: var(--texto-sm); }
    .cargando { padding: var(--esp-5); color: var(--texto-suave); }
    .nota { display: flex; align-items: center; gap: var(--esp-2); padding: var(--esp-4) var(--esp-5);
      font-size: var(--texto-sm); color: var(--texto-tenue); }
  `,
})
export class Sesiones {
  private api = inject(CuentaApi);
  private avisos = inject(Avisos);
  private confirmacion = inject(Confirmacion);
  protected icono = Icono;

  protected sesiones = rxResource({ stream: () => this.api.sesiones() });
  protected otras = computed(() => (this.sesiones.hasValue() ? this.sesiones.value().filter((s) => !s.actual) : []));
  protected ocupado = signal(false);
  protected cerrando = signal<string | null>(null);
  private errorAccion = signal<ReturnType<typeof leerError> | null>(null);
  protected error = computed(() => this.errorAccion() ?? (this.sesiones.error() ? leerError(this.sesiones.error()) : null));

  equipo(s: SesionAbierta) {
    return s.agente ? resumirAgente(s.agente) : 'Equipo desconocido';
  }

  esMovil(s: SesionAbierta) {
    return /Android|iPhone|iPad|Mobile/.test(s.agente ?? '');
  }

  async cerrar(s: SesionAbierta) {
    this.errorAccion.set(null);
    this.cerrando.set(s.id);
    try {
      await firstValueFrom(this.api.cerrarSesion(s.id));
      this.avisos.exito('Sesión cerrada', this.equipo(s));
      this.sesiones.reload();
    } catch (e) {
      this.errorAccion.set(leerError(e));
    } finally {
      this.cerrando.set(null);
    }
  }

  async cerrarOtras() {
    const n = this.otras().length;
    const ok = await this.confirmacion.confirmar({
      titulo: 'Cerrar las demás sesiones',
      mensaje: n === 1 ? 'Se cerrará la sesión del otro equipo. Esta seguirá abierta.'
        : `Se cerrarán las sesiones de ${n} equipos. Esta seguirá abierta.`,
      confirmar: 'Cerrar sesiones', peligro: true,
    });
    if (!ok) return;
    this.errorAccion.set(null);
    this.ocupado.set(true);
    try {
      const r = await firstValueFrom(this.api.cerrarOtras());
      this.avisos.exito(r.cerradas === 1 ? '1 sesión cerrada' : `${r.cerradas} sesiones cerradas`);
      this.sesiones.reload();
    } catch (e) {
      this.errorAccion.set(leerError(e));
    } finally {
      this.ocupado.set(false);
    }
  }
}
