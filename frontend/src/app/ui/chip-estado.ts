import { Component, computed, input } from '@angular/core';

export type Tono = 'exito' | 'aviso' | 'peligro' | 'info' | 'neutro' | 'accion';

/** Tono y etiqueta legible de cada estado del dominio. El color nunca va solo: siempre acompaña al texto. */
const ESTADOS: Record<string, [Tono, string]> = {
  ACTIVO: ['exito', 'Activo'],
  INACTIVO: ['neutro', 'Inactivo'],
  ACTIVA: ['exito', 'Activa'],
  CERRADA: ['neutro', 'Cerrada'],
  SOLICITADO: ['aviso', 'Solicitado'],
  APROBADO: ['info', 'Aprobado'],
  RECHAZADO: ['peligro', 'Rechazado'],
  DESEMBOLSADO: ['accion', 'Desembolsado'],
  CANCELADO: ['exito', 'Cancelado'],
  PENDIENTE: ['aviso', 'Pendiente'],
  PAGADA: ['exito', 'Pagada'],
  VENCIDA: ['peligro', 'Vencida'],
  CONFIRMADO: ['exito', 'Confirmado'],
  FALLIDO: ['peligro', 'Fallido'],
  REVERSADO: ['neutro', 'Reversado'],
  BLOQUEADO: ['peligro', 'Bloqueado'],
};

export function tonoDe(estado: string): [Tono, string] {
  return ESTADOS[estado] ?? ['neutro', estado.charAt(0) + estado.slice(1).toLowerCase().replaceAll('_', ' ')];
}

@Component({
  selector: 'app-chip-estado',
  template: `<span class="punto" aria-hidden="true"></span>{{ etiqueta() ?? datos()[1] }}`,
  host: { '[class]': "'chip ' + (tono() ?? datos()[0])" },
  styles: `
    :host { display: inline-flex; align-items: center; gap: 6px; height: 1.375rem; padding: 0 0.5rem 0 0.4375rem;
      border-radius: var(--radio-pildora); font-size: var(--texto-xs); font-weight: var(--peso-semi); white-space: nowrap;
      background: var(--fondo-chip); color: var(--texto-chip); vertical-align: middle; letter-spacing: 0.01em; }
    .punto { width: 6px; height: 6px; border-radius: 50%; background: currentColor; }
    :host(.exito) { --fondo-chip: var(--exito-suave); --texto-chip: var(--exito-texto); }
    :host(.aviso) { --fondo-chip: var(--aviso-suave); --texto-chip: var(--aviso-texto); }
    :host(.peligro) { --fondo-chip: var(--peligro-suave); --texto-chip: var(--peligro-texto); }
    :host(.info) { --fondo-chip: var(--info-suave); --texto-chip: var(--info-texto); }
    :host(.accion) { --fondo-chip: var(--accion-suave); --texto-chip: var(--accion-suave-texto); }
    :host(.neutro) { --fondo-chip: var(--superficie-sutil); --texto-chip: var(--texto-suave); }
  `,
})
export class ChipEstado {
  valor = input.required<string>();
  /** Fuerza un tono distinto del que corresponde al estado. */
  tono = input<Tono>();
  etiqueta = input<string>();
  protected datos = computed(() => tonoDe(this.valor()));
}
