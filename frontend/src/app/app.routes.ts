import { isDevMode } from '@angular/core';
import { Routes } from '@angular/router';
import { Shell } from './layout/shell';

export const routes: Routes = [
  {
    path: '',
    component: Shell,
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'socios' },
      { path: 'socios', title: 'Socios · SecuraBank', loadComponent: () => import('./socios/socios-lista').then((m) => m.SociosLista) },
      { path: 'socios/nuevo', title: 'Nuevo socio · SecuraBank', loadComponent: () => import('./socios/socio-form').then((m) => m.SocioForm) },
      { path: 'socios/:id', title: 'Socio · SecuraBank', loadComponent: () => import('./socios/socio-detalle').then((m) => m.SocioDetalle) },
      { path: 'socios/:id/editar', title: 'Editar socio · SecuraBank', loadComponent: () => import('./socios/socio-form').then((m) => m.SocioForm) },
      { path: 'cuentas/:id', title: 'Cuenta · SecuraBank', loadComponent: () => import('./cuentas/cuenta-detalle').then((m) => m.CuentaDetalle) },
      { path: 'creditos', title: 'Créditos · SecuraBank', loadComponent: () => import('./creditos/creditos-lista').then((m) => m.CreditosLista) },
      { path: 'creditos/nuevo', title: 'Solicitud de crédito · SecuraBank', loadComponent: () => import('./creditos/credito-solicitud').then((m) => m.CreditoSolicitud) },
      { path: 'creditos/:id', title: 'Crédito · SecuraBank', loadComponent: () => import('./creditos/credito-detalle').then((m) => m.CreditoDetalle) },
      ...(isDevMode()
        ? [{ path: 'diseno', title: 'Sistema de diseño · SecuraBank', loadComponent: () => import('./diseno/catalogo').then((m) => m.Catalogo) }]
        : []),
      { path: '**', title: 'Página no encontrada · SecuraBank', loadComponent: () => import('./layout/no-encontrada').then((m) => m.NoEncontrada) },
    ],
  },
];
