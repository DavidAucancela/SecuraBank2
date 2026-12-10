import { inject } from '@angular/core';
import { CanActivateFn, CanMatchFn, Router } from '@angular/router';
import { Rol } from './modelos';
import { Sesion } from './sesion';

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
export const soloInvitado: CanMatchFn = () => {
  const sesion = inject(Sesion);
  return !sesion.autenticado() || inject(Router).createUrlTree(['/']);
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

/** Solo rutas internas: evita que ?volver= se use para redirigir a otro sitio. */
export function rutaSegura(volver: string | null | undefined): string {
  return volver && volver.startsWith('/') && !volver.startsWith('//') && !volver.startsWith('/\\') ? volver : '/';
}
