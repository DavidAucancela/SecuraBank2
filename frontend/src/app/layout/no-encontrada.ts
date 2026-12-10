import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Boton, Icono, Vacio } from '../ui';

@Component({
  imports: [Vacio, Boton, RouterLink],
  template: `
    <section class="tarjeta">
      <app-vacio [icono]="icono.buscar" titulo="No encontramos esta página"
                 mensaje="La dirección no existe o cambió. Vuelva al inicio para continuar.">
        <a appBoton routerLink="/">Ir al inicio</a>
      </app-vacio>
    </section>
  `,
})
export class NoEncontrada {
  protected icono = Icono;
}
