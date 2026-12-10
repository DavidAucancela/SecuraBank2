import { Directive, TemplateRef, ViewContainerRef, effect, inject, input } from '@angular/core';
import { Rol } from './modelos';
import { Sesion } from './sesion';

/**
 * Muestra el contenido solo si el usuario tiene alguno de los roles. Es comodidad, no seguridad:
 * el servidor vuelve a comprobar el permiso en cada petición.
 * <button *siRol="'ADMIN'">Cerrar cuenta</button>
 */
@Directive({ selector: '[siRol]' })
export class SiRol {
  siRol = input.required<Rol | Rol[]>();

  constructor() {
    const plantilla = inject(TemplateRef);
    const vista = inject(ViewContainerRef);
    const sesion = inject(Sesion);
    let visible = false;
    effect(() => {
      const roles = this.siRol();
      const debe = sesion.tieneRol(...(Array.isArray(roles) ? roles : [roles]));
      if (debe && !visible) vista.createEmbeddedView(plantilla);
      if (!debe && visible) vista.clear();
      visible = debe;
    });
  }
}
