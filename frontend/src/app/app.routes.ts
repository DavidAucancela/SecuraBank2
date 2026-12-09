import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'socios' },
  { path: 'socios', title: 'Socios', loadComponent: () => import('./socios/socios-lista').then((m) => m.SociosLista) },
  { path: 'socios/nuevo', title: 'Nuevo socio', loadComponent: () => import('./socios/socio-form').then((m) => m.SocioForm) },
  { path: 'socios/:id', title: 'Socio', loadComponent: () => import('./socios/socio-detalle').then((m) => m.SocioDetalle) },
  { path: 'socios/:id/editar', title: 'Editar socio', loadComponent: () => import('./socios/socio-form').then((m) => m.SocioForm) },
  { path: 'cuentas/:id', title: 'Cuenta', loadComponent: () => import('./cuentas/cuenta-detalle').then((m) => m.CuentaDetalle) },
  { path: 'creditos', title: 'Créditos', loadComponent: () => import('./creditos/creditos-lista').then((m) => m.CreditosLista) },
  { path: 'creditos/nuevo', title: 'Solicitud de crédito', loadComponent: () => import('./creditos/credito-solicitud').then((m) => m.CreditoSolicitud) },
  { path: 'creditos/:id', title: 'Crédito', loadComponent: () => import('./creditos/credito-detalle').then((m) => m.CreditoDetalle) },
  { path: '**', redirectTo: 'socios' },
];
