/** Nombres legibles de las reglas de aprobación (los códigos los define el servidor). */
export const REGLAS: Record<string, string> = {
  SOCIO_ACTIVO: 'Socio activo',
  CUENTA_VALIDA: 'Cuenta de ahorro válida',
  ANTIGUEDAD_MINIMA: 'Antigüedad mínima',
  ENCAJE: 'Encaje en ahorros',
  CAPACIDAD_PAGO: 'Capacidad de pago',
};

export const nombreRegla = (codigo: string) => REGLAS[codigo] ?? codigo;
