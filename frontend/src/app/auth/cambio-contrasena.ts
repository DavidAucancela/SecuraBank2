import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { FormField, form, required, submit, validate } from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';
import { rxResource } from '@angular/core/rxjs-interop';
import { leerError } from '../core/errores';
import { CuentaApi } from './auth-api';
import { Alerta, Avisos, Boton, Campo, Control, Icono, IconoSvg } from '../ui';
import { VerContrasena } from './campo-contrasena';
import { rutaSegura } from './guardas';
import { MedidorContrasena } from './medidor-contrasena';
import { evaluarContrasena } from './politica-contrasena';
import { Sesion } from './sesion';

interface Modelo { actual: string; nueva: string; confirmacion: string }

/**
 * Cambio de contraseña. Obligatorio tras recibir una temporal (primer ingreso o restablecimiento);
 * también disponible desde el menú del usuario. Al cambiarla se cierran las demás sesiones.
 */
@Component({
  selector: 'app-cambio-contrasena',
  imports: [FormField, RouterLink, Campo, Control, Boton, Alerta, IconoSvg, VerContrasena, MedidorContrasena],
  template: `
    <main class="pantalla">
      <form class="tarjeta panel" novalidate (submit)="guardar($event)" aria-labelledby="titulo-cambio">
        <span class="icono-cabecera"><svg [appIcono]="icono.llave" size="22"></svg></span>
        <h1 id="titulo-cambio">{{ obligatorio() ? 'Elija su contraseña' : 'Cambiar contraseña' }}</h1>
        @if (obligatorio()) {
          <app-alerta tono="info">
            Ingresó con una contraseña temporal. Antes de continuar, reemplácela por una que solo usted conozca.
          </app-alerta>
        } @else {
          <p class="sub">Al cambiarla se cerrarán sus sesiones abiertas en otros equipos.</p>
        }
        @if (errorGeneral(); as e) { <app-alerta tono="peligro">{{ e }}</app-alerta> }

        <app-campo #cActual [etiqueta]="obligatorio() ? 'Contraseña temporal' : 'Contraseña actual'"
                   [campo]="f.actual" [error]="errores()['actual']">
          <input appControl class="con-sufijo" [type]="ver().actual ? 'text' : 'password'" [formField]="f.actual"
                 (input)="limpiarError('actual')" autocomplete="current-password" data-autofocus />
          <app-ver-contrasena sufijo [visible]="ver().actual" (visibleChange)="alternar('actual', $event)" [control]="cActual.idControl" />
        </app-campo>

        <app-campo #cNueva etiqueta="Nueva contraseña" [campo]="f.nueva" [error]="errores()['nueva']"
                   ayuda="Una frase de varias palabras es fácil de recordar y difícil de adivinar.">
          <input appControl class="con-sufijo" [type]="ver().nueva ? 'text' : 'password'" [formField]="f.nueva"
                 (input)="limpiarError('nueva')" autocomplete="new-password" />
          <app-ver-contrasena sufijo [visible]="ver().nueva" (visibleChange)="alternar('nueva', $event)" [control]="cNueva.idControl" />
        </app-campo>
        @if (politica.value(); as p) {
          <app-medidor-contrasena [contrasena]="modelo().nueva" [usuario]="usuario()" [politica]="p" />
        }

        <app-campo #cConf etiqueta="Repita la nueva contraseña" [campo]="f.confirmacion">
          <input appControl class="con-sufijo" [type]="ver().nueva ? 'text' : 'password'" [formField]="f.confirmacion"
                 autocomplete="new-password" />
        </app-campo>

        <div class="pie">
          @if (obligatorio()) {
            <button appBoton variante="fantasma" type="button" (click)="sesion.salir()">
              <svg [appIcono]="icono.salir" size="16"></svg>Salir
            </button>
          } @else {
            <a appBoton variante="secundario" [routerLink]="destino()">Cancelar</a>
          }
          <button appBoton type="submit" [cargando]="enviando()">Guardar contraseña</button>
        </div>
      </form>
    </main>
  `,
  styles: `
    :host { display: block; min-height: 100dvh; background: var(--fondo); }
    .pantalla { display: grid; place-items: center; min-height: 100dvh; padding: var(--esp-6) var(--esp-4); }
    .panel { width: min(28rem, 100%); padding: var(--esp-8); display: flex; flex-direction: column; gap: var(--esp-4); }
    .icono-cabecera { display: grid; place-items: center; width: 3rem; height: 3rem; border-radius: var(--radio-lg);
      background: var(--accion-suave); color: var(--accion-suave-texto); }
    h1 { font-size: var(--texto-2xl); }
    .sub { margin-top: calc(-1 * var(--esp-2)); color: var(--texto-suave); }
    .con-sufijo { padding-right: 2.75rem; }
    .pie { display: flex; justify-content: flex-end; gap: var(--esp-2); margin-top: var(--esp-2); }
    @media (max-width: 480px) { .panel { padding: var(--esp-6) var(--esp-4); } }
  `,
})
export class CambioContrasena {
  protected sesion = inject(Sesion);
  private router = inject(Router);
  private avisos = inject(Avisos);
  private cuenta = inject(CuentaApi);
  protected icono = Icono;

  volver = input<string>();

  protected obligatorio = this.sesion.debeCambiarContrasena;
  protected usuario = computed(() => this.sesion.usuario()?.usuario ?? '');
  protected destino = computed(() => rutaSegura(this.volver()));

  protected modelo = signal<Modelo>({ actual: '', nueva: '', confirmacion: '' });
  protected f = form(this.modelo, (p) => {
    required(p.actual, { message: 'Ingrese su contraseña actual' });
    required(p.nueva, { message: 'Ingrese la nueva contraseña' });
    validate(p.nueva, ({ value }) => {
      if (!value()) return null;
      const politica = this.politica.value();
      if (!politica) return null; // sin la política, valida solo el servidor
      const regla = evaluarContrasena(value(), this.usuario(), politica).reglas.find((r) => !r.cumple);
      return regla ? { kind: 'politica', message: `Falta: ${regla.texto.toLowerCase()}` } : null;
    });
    validate(p.nueva, ({ value, valueOf }) =>
      value() && value() === valueOf(p.actual) ? { kind: 'igual', message: 'Debe ser distinta de la actual' } : null);
    required(p.confirmacion, { message: 'Repita la nueva contraseña' });
    validate(p.confirmacion, ({ value, valueOf }) =>
      value() && value() !== valueOf(p.nueva) ? { kind: 'distinta', message: 'No coincide con la nueva contraseña' } : null);
  });

  /** Las reglas vienen del servidor; si no cargan, el servidor valida igual al guardar. */
  protected politica = rxResource({ stream: () => this.cuenta.politica() });
  protected ver = signal({ actual: false, nueva: false });
  protected enviando = signal(false);
  protected errores = signal<Record<string, string>>({});
  protected errorGeneral = signal<string | null>(null);

  limpiarError(campo: string) {
    if (this.errores()[campo]) this.errores.update(({ [campo]: _, ...resto }) => resto);
  }

  alternar(campo: 'actual' | 'nueva', visible: boolean) {
    this.ver.update((v) => ({ ...v, [campo]: visible }));
  }

  async guardar(e: Event) {
    e.preventDefault();
    this.errores.set({});
    this.errorGeneral.set(null);
    await submit(this.f, async () => {
      this.enviando.set(true);
      try {
        const { actual, nueva } = this.modelo();
        await this.sesion.cambiarContrasena(actual, nueva);
        this.avisos.exito('Contraseña actualizada', 'Se cerraron sus otras sesiones.');
        await this.router.navigateByUrl(this.destino());
      } catch (err) {
        const api = leerError(err);
        if (err instanceof HttpErrorResponse && err.status === 423) {
          // Demasiados intentos con la contraseña actual: el servidor bloqueó la cuenta y cerró sus sesiones
          await this.sesion.salir('bloqueada');
          return undefined;
        }
        if (err instanceof HttpErrorResponse && err.status === 400 && Object.keys(api.campos).length) {
          this.errores.set(api.campos);
        } else {
          this.errorGeneral.set(api.mensaje);
        }
      } finally {
        this.enviando.set(false);
      }
      return undefined;
    });
  }
}
