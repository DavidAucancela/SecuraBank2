import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Sesion } from '../auth/sesion';
import { Boton, Icono, Vacio } from '../ui';

/** Destino de las rutas protegidas por rol (canMatch) cuando el usuario no lo tiene. */
@Component({
  imports: [Vacio, Boton, RouterLink],
  template: `
    <section class="tarjeta">
      <app-vacio [icono]="icono.bloqueo" titulo="No tiene permiso para ver esta página"
                 [mensaje]="'Su usuario (' + roles() + ') no incluye este acceso. Si lo necesita, pídalo a un administrador.'">
        <a appBoton routerLink="/">Ir al inicio</a>
      </app-vacio>
    </section>
  `,
})
export class SinPermiso {
  private sesion = inject(Sesion);
  protected icono = Icono;
  protected roles = () => (this.sesion.usuario()?.roles ?? []).map((r) => ({ ADMIN: 'administrador', ASESOR: 'asesor', INVITADO: 'invitado' })[r]).join(', ');
}
