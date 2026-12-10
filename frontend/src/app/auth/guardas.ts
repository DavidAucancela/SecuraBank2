import { inject } from '@angular/core';
import { CanActivateFn, CanMatchFn, Router } from '@angular/router';
import { Rol } from './modelos';
import { Sesion } from './sesion';

export { rutaSegura } from './ruta-segura';

/** Rutas de la aplicación: exige sesión y, si la contraseña es temporal, obliga a cambiarla antes de seguir. */
export const soloAutenticado: CanActivateFn = (_ruta, estado) => {
  const sesion = inject(Sesion);
  const router = inject(Router);
  if (!sesion.autenticado()) {
    return router.createUrlTree(['/ingresar'], { queryParams: { volver: estado.url === '/' ? null : estado.url } });
  }
  if (sesion.debeCambiarContrasena()) {
    return router.createUrlTree(['/cambiar-contrasena'], { queryParams: { volver: estado.url === '/' ? null : estado.url } });
  }
  return true;
};

/** Cambio de contraseña: basta con tener sesión (también con la contraseña temporal). */
export const conSesion: CanActivateFn = () => {
  const sesion = inject(Sesion);
  return sesion.autenticado() || inject(Router).createUrlTree(['/ingresar']);
};

/** Pantalla de ingreso: con sesión abierta no tiene sentido; va al inicio. */
export const soloSinSesion: CanMatchFn = () => {
  const sesion = inject(Sesion);
  return !sesion.autenticado() || inject(Router).createUrlTree(['/']);
};

/** Pantallas que escriben (alta y edición): el invitado no entra ni escribiendo la dirección. */
export const soloOperadores: CanActivateFn = () => {
  const sesion = inject(Sesion);
  return sesion.puedeOperar() || inject(Router).createUrlTree(['/sin-permiso']);
};

/**
 * Rutas restringidas por rol. canMatch: sin el rol, el código de la página ni siquiera se descarga.
 * canMatch se evalúa antes que las guardas del shell, así que aquí también se resuelve el caso sin sesión.
 */
export function conRol(...roles: Rol[]): CanMatchFn {
  return (_ruta, segmentos) => {
    const sesion = inject(Sesion);
    const router = inject(Router);
    if (!sesion.autenticado()) {
      return router.createUrlTree(['/ingresar'], { queryParams: { volver: '/' + segmentos.map((s) => s.path).join('/') } });
    }
    return sesion.tieneRol(...roles) || router.createUrlTree(['/sin-permiso']);
  };
}

