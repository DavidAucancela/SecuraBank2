import { CdkMenu, CdkMenuItem, CdkMenuTrigger } from '@angular/cdk/menu';
import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Observable, firstValueFrom } from 'rxjs';
import { UsuariosApi } from '../auth/auth-api';
import { Usuario } from '../auth/modelos';
import { Sesion } from '../auth/sesion';
import { leerError } from '../core/errores';
import { Avatar, Avisos, Boton, ChipEstado, Confirmacion, Encabezado, ErrorComponent, Esqueleto, Icono, IconoSvg, Paginador, Vacio } from '../ui';
import { DialogosUsuario } from './dialogos';

@Component({
  imports: [FormsModule, DatePipe, CdkMenuTrigger, CdkMenu, CdkMenuItem, IconoSvg, Avatar, Boton, ChipEstado, Encabezado,
    ErrorComponent, Esqueleto, Paginador, Vacio],
  template: `
    <app-encabezado titulo="Usuarios" subtitulo="Personas que ingresan al sistema y su rol.">
      <button appBoton acciones type="button" (click)="crear()">
        <svg [appIcono]="icono.agregar" size="18"></svg>Nuevo usuario
      </button>
    </app-encabezado>

    <section class="tarjeta">
      <div class="filtros">
        <form class="buscador" role="search" (ngSubmit)="buscar()">
          <svg [appIcono]="icono.buscar" size="16"></svg>
          <input class="control" name="texto" [(ngModel)]="texto" placeholder="Buscar por usuario o nombre"
                 aria-label="Buscar usuario por nombre o usuario" />
        </form>
      </div>

      @if (error(); as e) { <div class="relleno"><app-error [error]="e" /></div> }

      <div class="tabla-contenedor">
        <table class="tabla">
          <caption class="sr-only">Usuarios del sistema</caption>
          <thead>
            <tr>
              <th scope="col">Usuario</th><th scope="col">Rol</th><th scope="col">Estado</th>
              <th scope="col">Último acceso</th><th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          @if (usuarios.hasValue()) {
            <tbody>
              @for (u of usuarios.value().content; track u.id) {
                <tr [class.atenuada]="!u.activo">
                  <td>
                    <div class="persona">
                      <app-avatar [nombre]="u.nombre" />
                      <div class="lineas">
                        <span class="nombre">{{ u.nombre }} @if (u.id === miId()) { <span class="yo">Usted</span> }</span>
                        <span class="secundaria"><span class="mono">{{ u.usuario }}</span>@if (u.email) { · {{ u.email }} }</span>
                      </div>
                    </div>
                  </td>
                  <td>{{ nombreRol(u) }}</td>
                  <td>
                    <div class="chips">
                      <app-chip-estado [valor]="u.activo ? 'ACTIVO' : 'INACTIVO'" />
                      @if (u.bloqueadoHasta) {
                        <app-chip-estado valor="BLOQUEADO" [attr.title]="'Hasta las ' + (u.bloqueadoHasta | date: 'shortTime')" />
                      }
                      @if (u.debeCambiarContrasena && u.activo) { <app-chip-estado valor="TEMPORAL" tono="aviso" etiqueta="Contraseña temporal" /> }
                    </div>
                  </td>
                  <td>{{ u.ultimoAcceso ? (u.ultimoAcceso | date: 'medium') : 'Nunca' }}</td>
                  <td class="acciones-fila">
                    <button appBoton variante="fantasma" soloIcono tamano="sm" type="button" [cdkMenuTriggerFor]="menu"
                            [cdkMenuTriggerData]="{ $implicit: u }" [attr.aria-label]="'Acciones para ' + u.nombre">
                      <svg [appIcono]="icono.opciones" size="18"></svg>
                    </button>
                  </td>
                </tr>
              }
            </tbody>
          } @else if (usuarios.isLoading()) {
            <tbody appEsqueleto [columnas]="5"></tbody>
          }
        </table>
        @if (usuarios.hasValue() && !usuarios.value().content.length) {
          <app-vacio [icono]="icono.usuarios" titulo="No hay usuarios con esa búsqueda" mensaje="Pruebe con otra parte del nombre o del usuario." />
        }
      </div>
      @if (usuarios.hasValue()) {
        <app-paginador [pagina]="usuarios.value().page.number" [paginas]="usuarios.value().page.totalPages"
                       [total]="usuarios.value().page.totalElements" [tamano]="usuarios.value().page.size" (cambio)="pagina.set($event)" />
      }
    </section>

    <ng-template #menu let-u>
      <div class="menu" cdkMenu>
        <button class="menu-item" cdkMenuItem (cdkMenuItemTriggered)="editar(u)">
          <svg [appIcono]="icono.editar" size="16"></svg><span>Editar</span>
        </button>
        @if (u.bloqueadoHasta) {
          <button class="menu-item" cdkMenuItem (cdkMenuItemTriggered)="desbloquear(u)">
            <svg [appIcono]="icono.desbloquear" size="16"></svg><span>Desbloquear</span>
          </button>
        }
        @if (u.activo) {
          <button class="menu-item" cdkMenuItem (cdkMenuItemTriggered)="restablecer(u)">
            <svg [appIcono]="icono.llave" size="16"></svg><span>Restablecer contraseña</span>
          </button>
        }
        @if (u.id !== miId()) {
          <div class="menu-separador" role="separator"></div>
          @if (u.activo) {
            <button class="menu-item peligro" cdkMenuItem (cdkMenuItemTriggered)="inactivar(u)">
              <svg [appIcono]="icono.inactivar" size="16"></svg><span>Inactivar</span>
            </button>
          } @else {
            <button class="menu-item" cdkMenuItem (cdkMenuItemTriggered)="activar(u)">
              <svg [appIcono]="icono.activar" size="16"></svg><span>Activar</span>
            </button>
          }
        }
      </div>
    </ng-template>
  `,
  styles: `
    .relleno { padding: var(--esp-4) var(--esp-4) 0; }
    .nombre { font-weight: var(--peso-medio); }
    .yo { margin-left: var(--esp-1); padding: 1px 6px; border-radius: var(--radio-pildora); font-size: var(--texto-xs);
      background: var(--accion-suave); color: var(--accion-suave-texto); font-weight: var(--peso-semi); }
    .chips { display: flex; flex-wrap: wrap; gap: var(--esp-1); }
    .acciones-fila { width: 1%; text-align: right; }
    tr.atenuada td:not(.acciones-fila) { color: var(--texto-tenue); }
    .menu-item.peligro { color: var(--peligro-texto); }
  `,
})
export class Usuarios {
  private api = inject(UsuariosApi);
  private avisos = inject(Avisos);
  private confirmacion = inject(Confirmacion);
  private dialogos = inject(DialogosUsuario);
  private sesion = inject(Sesion);
  protected icono = Icono;

  protected texto = '';
  private busqueda = signal('');
  protected pagina = signal(0);
  private errorAccion = signal<ReturnType<typeof leerError> | null>(null);
  protected miId = computed(() => this.sesion.usuario()?.id);

  protected usuarios = rxResource({
    params: () => ({ pagina: this.pagina(), texto: this.busqueda() }),
    stream: ({ params }) => this.api.listar(params.pagina, params.texto),
  });
  protected error = computed(() => this.errorAccion() ?? (this.usuarios.error() ? leerError(this.usuarios.error()) : null));

  nombreRol(u: Usuario) {
    return u.roles.includes('ADMIN') ? 'Administrador' : 'Asesor';
  }

  buscar() {
    this.busqueda.set(this.texto.trim());
    this.pagina.set(0);
  }

  async crear() {
    const r = await this.dialogos.editar(null);
    if (r?.tipo !== 'creado') return;
    this.usuarios.reload();
    await this.dialogos.mostrarTemporal(r.temporal, 'creado');
  }

  async editar(u: Usuario) {
    const r = await this.dialogos.editar(u);
    if (r?.tipo !== 'actualizado') return;
    this.avisos.exito('Usuario actualizado', r.usuario.nombre);
    this.usuarios.reload();
  }

  async restablecer(u: Usuario) {
    const ok = await this.confirmacion.confirmar({
      titulo: 'Restablecer contraseña',
      mensaje: `${u.nombre} recibirá una contraseña temporal y se cerrarán sus sesiones abiertas.`,
      confirmar: 'Restablecer',
    });
    if (!ok) return;
    try {
      const temporal = await firstValueFrom(this.api.restablecer(u.id));
      this.usuarios.reload();
      await this.dialogos.mostrarTemporal(temporal, 'restablecida');
    } catch (e) {
      this.errorAccion.set(leerError(e));
    }
  }

  desbloquear(u: Usuario) {
    void this.ejecutar(this.api.desbloquear(u.id), 'Usuario desbloqueado', u.nombre);
  }

  activar(u: Usuario) {
    void this.ejecutar(this.api.activar(u.id), 'Usuario activado', u.nombre);
  }

  async inactivar(u: Usuario) {
    const ok = await this.confirmacion.confirmar({
      titulo: 'Inactivar usuario',
      mensaje: `${u.nombre} no podrá ingresar y se cerrarán sus sesiones abiertas. Puede activarlo de nuevo cuando quiera.`,
      confirmar: 'Inactivar', peligro: true,
    });
    if (ok) await this.ejecutar(this.api.inactivar(u.id), 'Usuario inactivado', u.nombre);
  }

  private async ejecutar(accion: Observable<Usuario>, titulo: string, detalle: string) {
    this.errorAccion.set(null);
    try {
      await firstValueFrom(accion);
      this.avisos.exito(titulo, detalle);
      this.usuarios.reload();
    } catch (e) {
      this.errorAccion.set(leerError(e));
    }
  }
}
