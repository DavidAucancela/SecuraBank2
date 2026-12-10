import { isDevMode } from '@angular/core';
import type { IconNode } from 'lucide';
import { Icono } from '../ui/iconos';

export interface ItemNav {
  etiqueta: string;
  ruta: string;
  icono: IconNode;
  exacto?: boolean;
}
export interface GrupoNav {
  titulo: string;
  items: ItemNav[];
}

/** Menú lateral. Las fases siguientes agregan Inicio, Pagos pendientes y Administración (según rol). */
export const NAVEGACION: GrupoNav[] = [
  {
    titulo: 'Operación',
    items: [
      { etiqueta: 'Socios', ruta: '/socios', icono: Icono.socios },
      { etiqueta: 'Créditos', ruta: '/creditos', icono: Icono.credito },
    ],
  },
  ...(isDevMode() ? [{ titulo: 'Desarrollo', items: [{ etiqueta: 'Sistema de diseño', ruta: '/diseno', icono: Icono.diseno }] }] : []),
];
