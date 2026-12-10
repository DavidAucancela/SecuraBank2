import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { API } from '../core/api';
import { Sesion } from './sesion';

const RUTAS_DE_SESION = /\/auth\/(login|refresh|logout)$/;

/**
 * Agrega el token a cada llamada a la API. Ante un 401 (token vencido) renueva la sesión una vez y repite
 * la petición: el servidor la rechazó sin procesarla, así que repetirla es seguro. Si la sesión ya no es
 * válida, vuelve al ingreso.
 */
export const autorizacion: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(API)) return next(req);
  const sesion = inject(Sesion);
  const deSesion = RUTAS_DE_SESION.test(req.url);

  const preparar = (r: HttpRequest<unknown>) => {
    // X-Requested-With: servicio-auth la exige para renovar y salir (defensa contra CSRF)
    let headers = r.headers.set('X-Requested-With', 'XMLHttpRequest');
    const token = sesion.token();
    if (!deSesion && token) headers = headers.set('Authorization', `Bearer ${token}`);
    return r.clone({ headers });
  };

  const tokenEnviado = sesion.token();
  return next(preparar(req)).pipe(
    catchError((e: unknown) => {
      if (deSesion || !(e instanceof HttpErrorResponse) || e.status !== 401 || !sesion.autenticado()) {
        return throwError(() => e);
      }
      // Mientras viajaba la petición ya llegó un token nuevo (de otra petición o de otra pestaña): basta con repetirla
      if (sesion.token() !== tokenEnviado) return next(preparar(req));
      return from(sesion.renovar()).pipe(
        switchMap((resultado) => {
          if (resultado === 'ok') return next(preparar(req));
          if (resultado === 'expirada') sesion.expirar();
          return throwError(() => e);
        }),
      );
    }),
  );
};
