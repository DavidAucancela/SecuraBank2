import { Dialog, DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { Component, inject, Injectable, signal } from '@angular/core';
import { email, form, FormField, maxLength, pattern, required, submit } from '@angular/forms/signals';
import { firstValueFrom } from 'rxjs';
import { UsuariosApi } from '../auth/auth-api';
import { ContrasenaTemporal, Rol, Usuario } from '../auth/modelos';
import { leerError } from '../core/errores';
import { Alerta, Boton, Campo, Control, Icono, IconoSvg } from '../ui';

const ESTILO_DIALOGO = `
  .dialogo { width: min(32rem, calc(100vw - 2rem)); max-height: calc(100dvh - 2rem); overflow: auto;
    background: var(--superficie-elevada); border: 1px solid var(--borde); border-radius: var(--radio-xl);
    box-shadow: var(--sombra-3); padding: var(--esp-6); display: flex; flex-direction: column; gap: var(--esp-4); }
  h2 { font-size: var(--texto-lg); }
  .sub { margin-top: calc(-1 * var(--esp-3)); color: var(--texto-suave); font-size: var(--texto-md); }
  .pie { display: flex; justify-content: flex-end; gap: var(--esp-2); margin-top: var(--esp-2); }
`;

export const ROLES: { valor: Rol; etiqueta: string; descripcion: string }[] = [
  { valor: 'ASESOR', etiqueta: 'Asesor', descripcion: 'Atiende socios: cuentas, depósitos, retiros y créditos.' },
  { valor: 'ADMIN', etiqueta: 'Administrador', descripcion: 'Todo lo del asesor, además de cerrar cuentas, inactivar socios y administrar usuarios.' },
];

interface DatosUsuario { usuario: Usuario | null }
export type ResultadoUsuario = { tipo: 'creado'; temporal: ContrasenaTemporal } | { tipo: 'actualizado'; usuario: Usuario };

/** Crear o editar un usuario. Al crearlo, el servidor genera una contraseña temporal. */
@Component({
  imports: [FormField, Campo, Control, Boton, Alerta],
  template: `
    <form class="dialogo" novalidate (submit)="guardar($event)">
      <h2 id="dialogo-usuario-titulo">{{ datos.usuario ? 'Editar usuario' : 'Nuevo usuario' }}</h2>
      <p class="sub">
        @if (datos.usuario) { {{ datos.usuario.usuario }} · el nombre de usuario no se modifica. }
        @else { Recibirá una contraseña temporal que deberá cambiar al ingresar. }
      </p>
      @if (error(); as e) { <app-alerta tono="peligro">{{ e }}</app-alerta> }

      @if (!datos.usuario) {
        <app-campo etiqueta="Usuario" ayuda="3 a 50 caracteres: letras, números, punto o guion. Se usa para ingresar."
                   [campo]="f.usuario" [error]="errores()['usuario']">
          <input appControl [formField]="f.usuario" (input)="limpiarError('usuario')" autocomplete="off" autocapitalize="none" spellcheck="false" data-autofocus />
        </app-campo>
      }
      <app-campo etiqueta="Nombre completo" [campo]="f.nombre" [error]="errores()['nombre']">
        <input appControl [formField]="f.nombre" (input)="limpiarError('nombre')" autocomplete="off" [attr.data-autofocus]="datos.usuario ? '' : null" />
      </app-campo>
      <app-campo etiqueta="Correo" [opcional]="true" [campo]="f.email" [error]="errores()['email']">
        <input appControl type="email" [formField]="f.email" (input)="limpiarError('email')" autocomplete="off" />
      </app-campo>

      <fieldset class="roles">
        <legend>Rol</legend>
        @for (r of roles; track r.valor) {
          <label class="opcion-rol" [class.elegida]="modelo().rol === r.valor">
            <input type="radio" name="rol" [value]="r.valor" [checked]="modelo().rol === r.valor"
                   (change)="elegirRol(r.valor)" />
            <span><b>{{ r.etiqueta }}</b><small>{{ r.descripcion }}</small></span>
          </label>
        }
        @if (errores()['roles']; as e) { <p class="error-rol">{{ e }}</p> }
      </fieldset>

      <div class="pie">
        <button appBoton variante="secundario" type="button" (click)="ref.close()">Cancelar</button>
        <button appBoton type="submit" [cargando]="enviando()">{{ datos.usuario ? 'Guardar cambios' : 'Crear usuario' }}</button>
      </div>
    </form>
  `,
  styles: ESTILO_DIALOGO + `
    .roles { border: 0; padding: 0; margin: 0; display: grid; gap: var(--esp-2); }
    legend { font-size: var(--texto-sm); font-weight: var(--peso-medio); margin-bottom: 6px; }
    .opcion-rol { display: flex; gap: var(--esp-3); align-items: flex-start; padding: var(--esp-3); cursor: pointer;
      border: 1px solid var(--borde); border-radius: var(--radio); }
    .opcion-rol.elegida { border-color: var(--accion); background: var(--accion-suave); }
    .opcion-rol input { margin-top: 3px; accent-color: var(--accion); }
    .opcion-rol span { display: flex; flex-direction: column; gap: 2px; }
    .opcion-rol small { color: var(--texto-suave); font-size: var(--texto-sm); }
    .error-rol { color: var(--peligro-texto); font-size: var(--texto-xs); font-weight: var(--peso-medio); }
  `,
})
export class DialogoUsuario {
  protected ref = inject<DialogRef<ResultadoUsuario>>(DialogRef);
  protected datos = inject<DatosUsuario>(DIALOG_DATA);
  private api = inject(UsuariosApi);
  protected roles = ROLES;

  protected modelo = signal({
    usuario: this.datos.usuario?.usuario ?? '',
    nombre: this.datos.usuario?.nombre ?? '',
    email: this.datos.usuario?.email ?? '',
    rol: (this.datos.usuario?.roles.includes('ADMIN') ? 'ADMIN' : 'ASESOR') as Rol,
  });
  protected f = form(this.modelo, (p) => {
    required(p.usuario, { message: 'Ingrese el usuario' });
    pattern(p.usuario, /^[a-zA-Z0-9._-]{3,50}$/, { message: 'De 3 a 50 caracteres: letras, números, punto, guion o guion bajo' });
    required(p.nombre, { message: 'Ingrese el nombre' });
    maxLength(p.nombre, 120, { message: 'Máximo 120 caracteres' });
    email(p.email, { message: 'Correo inválido' });
    maxLength(p.email, 120, { message: 'Máximo 120 caracteres' });
  });
  protected enviando = signal(false);
  protected error = signal<string | null>(null);
  protected errores = signal<Record<string, string>>({});

  limpiarError(campo: string) {
    if (this.errores()[campo]) this.errores.update(({ [campo]: _, ...resto }) => resto);
  }

  elegirRol(rol: Rol) {
    this.modelo.update((m) => ({ ...m, rol }));
  }

  async guardar(e: Event) {
    e.preventDefault();
    this.error.set(null);
    this.errores.set({});
    await submit(this.f, async () => {
      const m = this.modelo();
      const datos = { nombre: m.nombre.trim(), email: m.email.trim() || null, roles: [m.rol] };
      this.enviando.set(true);
      try {
        const actual = this.datos.usuario;
        if (actual) {
          const usuario = await firstValueFrom(this.api.actualizar(actual.id, datos));
          this.ref.close({ tipo: 'actualizado', usuario });
        } else {
          const temporal = await firstValueFrom(this.api.crear({ ...datos, usuario: m.usuario.trim() }));
          this.ref.close({ tipo: 'creado', temporal });
        }
      } catch (err) {
        const api = leerError(err);
        if (Object.keys(api.campos).length) this.errores.set(api.campos);
        else this.error.set(api.mensaje);
      } finally {
        this.enviando.set(false);
      }
      return undefined;
    });
  }
}

interface DatosTemporal { temporal: ContrasenaTemporal; motivo: 'creado' | 'restablecida' }

/** Muestra la contraseña temporal una sola vez: el servidor no la guarda en claro y no se puede volver a consultar. */
@Component({
  imports: [Boton, Alerta, IconoSvg],
  template: `
    <div class="dialogo">
      <h2 id="dialogo-temporal-titulo">{{ datos.motivo === 'creado' ? 'Usuario creado' : 'Contraseña restablecida' }}</h2>
      <p class="sub">Entregue esta contraseña temporal a <b>{{ datos.temporal.usuario.nombre }}</b> por un canal seguro.
        Al ingresar deberá cambiarla.</p>

      <div class="credencial">
        <div><span class="rotulo">Usuario</span><span class="mono">{{ datos.temporal.usuario.usuario }}</span></div>
        <div>
          <span class="rotulo">Contraseña temporal</span>
          <span class="mono clave">{{ datos.temporal.contrasenaTemporal }}</span>
        </div>
        <button appBoton variante="secundario" tamano="sm" type="button" (click)="copiar()" data-autofocus>
          <svg [appIcono]="copiada() ? icono.confirmar : icono.copiar" size="16"></svg>{{ copiada() ? 'Copiada' : 'Copiar' }}
        </button>
      </div>
      <p class="sr-only" aria-live="polite">{{ copiada() ? 'Contraseña copiada al portapapeles' : '' }}</p>

      <app-alerta tono="aviso">Se muestra solo esta vez. Si se pierde, restablézcala de nuevo.</app-alerta>
      @if (datos.motivo === 'restablecida') {
        <p class="nota">Se cerraron las sesiones abiertas de este usuario y se levantó cualquier bloqueo.</p>
      }
      <div class="pie"><button appBoton type="button" (click)="ref.close()">Listo</button></div>
    </div>
  `,
  styles: ESTILO_DIALOGO + `
    .credencial { display: grid; grid-template-columns: 1fr auto; gap: var(--esp-3) var(--esp-4); align-items: end;
      padding: var(--esp-4); border-radius: var(--radio); background: var(--superficie-sutil); }
    .credencial > div { display: flex; flex-direction: column; gap: 2px; grid-column: 1; }
    .credencial button { grid-column: 2; grid-row: 2; }
    .rotulo { font-size: var(--texto-xs); color: var(--texto-tenue); }
    .clave { font-size: var(--texto-lg); font-weight: var(--peso-semi); letter-spacing: 0.04em; user-select: all; }
    .nota { font-size: var(--texto-sm); color: var(--texto-suave); }
  `,
})
export class DialogoContrasenaTemporal {
  protected ref = inject(DialogRef);
  protected datos = inject<DatosTemporal>(DIALOG_DATA);
  protected icono = Icono;
  protected copiada = signal(false);

  async copiar() {
    try {
      await navigator.clipboard.writeText(this.datos.temporal.contrasenaTemporal);
      this.copiada.set(true);
    } catch {
      // Sin permiso de portapapeles: el texto se puede seleccionar con un clic (user-select: all)
    }
  }
}

@Injectable({ providedIn: 'root' })
export class DialogosUsuario {
  private dialog = inject(Dialog);
  private comun = { backdropClass: 'velo', panelClass: 'dialogo-panel', autoFocus: '[data-autofocus]', restoreFocus: true };

  editar(usuario: Usuario | null): Promise<ResultadoUsuario | undefined> {
    const ref = this.dialog.open<ResultadoUsuario, DatosUsuario>(DialogoUsuario, {
      ...this.comun, data: { usuario }, ariaLabelledBy: 'dialogo-usuario-titulo',
    });
    return firstValueFrom(ref.closed);
  }

  mostrarTemporal(temporal: ContrasenaTemporal, motivo: DatosTemporal['motivo']): Promise<unknown> {
    // disableClose: que no se cierre por accidente (Esc o clic fuera) antes de copiarla
    const ref = this.dialog.open(DialogoContrasenaTemporal, {
      ...this.comun, data: { temporal, motivo }, ariaLabelledBy: 'dialogo-temporal-titulo', disableClose: true,
    });
    return firstValueFrom(ref.closed);
  }
}
