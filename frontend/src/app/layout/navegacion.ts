import { isDevMode } from '@angular/core';
import type { IconNode } from 'lucide';
import type { Rol } from '../auth/modelos';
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
  /** Si se indica, el grupo solo aparece para estos roles (el servidor vuelve a comprobarlo). */
  roles?: Rol[];
}

/** Menú lateral. Las fases siguientes agregan Inicio y Pagos pendientes. */
export const NAVEGACION: GrupoNav[] = [
  {
    titulo: 'Operación',
    items: [
      { etiqueta: 'Socios', ruta: '/socios', icono: Icono.socios },
      { etiqueta: 'Créditos', ruta: '/creditos', icono: Icono.credito },
    ],
  },
  {
    titulo: 'Administración',
    roles: ['ADMIN'],
    items: [
      { etiqueta: 'Usuarios', ruta: '/admin/usuarios', icono: Icono.usuarios },
      { etiqueta: 'Bitácora de accesos', ruta: '/admin/accesos', icono: Icono.auditoria },
    ],
  },
  ...(isDevMode() ? [{ titulo: 'Desarrollo', items: [{ etiqueta: 'Sistema de diseño', ruta: '/diseno', icono: Icono.diseno }] }] : []),
];
