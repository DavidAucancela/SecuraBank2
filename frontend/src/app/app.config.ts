import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, LOCALE_ID, inject, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es-EC';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { routes } from './app.routes';
import { autorizacion } from './auth/autorizacion';
import { Sesion } from './auth/sesion';

registerLocaleData(localeEs);

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withComponentInputBinding()),
    provideHttpClient(withFetch(), withInterceptors([autorizacion])),
    // Antes de la primera navegación: recupera la sesión desde la cookie para no mostrar el ingreso tras recargar
    provideAppInitializer(() => inject(Sesion).restaurar()),
    { provide: LOCALE_ID, useValue: 'es-EC' },
  ],
};
