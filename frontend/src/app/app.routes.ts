import { isDevMode } from '@angular/core';
import { Routes } from '@angular/router';
import { conRol, conSesion, soloAutenticado, soloOperadores, soloSinSesion } from './auth/guardas';
import { Shell } from './layout/shell';

export const routes: Routes = [
  {
    path: 'ingresar',
    title: 'Ingresar · SecuraBank',
    canMatch: [soloSinSesion],
    loadComponent: () => import('./auth/ingreso').then((m) => m.Ingreso),
  },
  {
    path: 'cambiar-contrasena',
    title: 'Cambiar contraseña · SecuraBank',
    canActivate: [conSesion],
    loadComponent: () => import('./auth/cambio-contrasena').then((m) => m.CambioContrasena),
  },
  {
    path: '',
    component: Shell,
    canActivate: [soloAutenticado],
    canActivateChild: [soloAutenticado],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'socios' },
      { path: 'socios', title: 'Socios · SecuraBank', loadComponent: () => import('./socios/socios-lista').then((m) => m.SociosLista) },
      { path: 'socios/nuevo', title: 'Nuevo socio · SecuraBank', canActivate: [soloOperadores], loadComponent: () => import('./socios/socio-form').then((m) => m.SocioForm) },
      { path: 'socios/:id', title: 'Socio · SecuraBank', loadComponent: () => import('./socios/socio-detalle').then((m) => m.SocioDetalle) },
      { path: 'socios/:id/editar', title: 'Editar socio · SecuraBank', canActivate: [soloOperadores], loadComponent: () => import('./socios/socio-form').then((m) => m.SocioForm) },
      { path: 'cuentas/:id', title: 'Cuenta · SecuraBank', loadComponent: () => import('./cuentas/cuenta-detalle').then((m) => m.CuentaDetalle) },
      { path: 'creditos', title: 'Créditos · SecuraBank', loadComponent: () => import('./creditos/creditos-lista').then((m) => m.CreditosLista) },
      { path: 'creditos/nuevo', title: 'Solicitud de crédito · SecuraBank', loadComponent: () => import('./creditos/credito-solicitud').then((m) => m.CreditoSolicitud) },
      { path: 'creditos/:id', title: 'Crédito · SecuraBank', loadComponent: () => import('./creditos/credito-detalle').then((m) => m.CreditoDetalle) },
      {
        path: 'admin',
        canMatch: [conRol('ADMIN')],
        children: [
          { path: '', pathMatch: 'full', redirectTo: 'usuarios' },
          { path: 'usuarios', title: 'Usuarios · SecuraBank', loadComponent: () => import('./admin/usuarios').then((m) => m.Usuarios) },
          { path: 'accesos', title: 'Bitácora de accesos · SecuraBank', loadComponent: () => import('./admin/accesos').then((m) => m.Accesos) },
        ],
      },
      { path: 'sesiones', title: 'Sesiones abiertas · SecuraBank', loadComponent: () => import('./auth/sesiones').then((m) => m.Sesiones) },
      { path: 'sin-permiso', title: 'Sin permiso · SecuraBank', loadComponent: () => import('./layout/sin-permiso').then((m) => m.SinPermiso) },
      ...(isDevMode()
        ? [{ path: 'diseno', title: 'Sistema de diseño · SecuraBank', loadComponent: () => import('./diseno/catalogo').then((m) => m.Catalogo) }]
        : []),
      { path: '**', title: 'Página no encontrada · SecuraBank', loadComponent: () => import('./layout/no-encontrada').then((m) => m.NoEncontrada) },
    ],
  },
];
