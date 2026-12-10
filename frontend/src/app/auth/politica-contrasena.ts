/**
 * Las mismas reglas que aplica servicio-auth (PoliticaContrasena.java), para avisar mientras se escribe.
 * El servidor sigue siendo quien decide.
 */
export const MINIMO = 12;
const PREVISIBLES = ['securabank', 'cooperativa', 'contrasena', 'contraseña', 'password', '123456789', 'qwertyuiop', 'abcdefgh'];

export interface Regla {
  texto: string;
  cumple: boolean;
}

export interface Evaluacion {
  reglas: Regla[];
  valida: boolean;
  /** 0 a 4, para el medidor. */
  fuerza: number;
  etiqueta: string;
}

export function evaluarContrasena(contrasena: string, usuario: string): Evaluacion {
  const minusculas = contrasena.toLowerCase();
  const distintos = new Set(contrasena).size;
  const hay = contrasena.length > 0;
  const reglas: Regla[] = [
    { texto: `Al menos ${MINIMO} caracteres`, cumple: contrasena.length >= MINIMO },
    { texto: 'No contiene su nombre de usuario', cumple: hay && (!usuario || !minusculas.includes(usuario.toLowerCase())) },
    { texto: 'Al menos 5 caracteres distintos', cumple: distintos >= 5 },
    { texto: 'Sin palabras previsibles (contraseña, cooperativa…)', cumple: hay && !PREVISIBLES.some((p) => minusculas.includes(p)) },
  ];
  const valida = reglas.every((r) => r.cumple);

  // Longitud ante todo (NIST); la variedad suma un poco
  let fuerza = 0;
  if (contrasena.length > 0) {
    const clases = [/[a-z]/, /[A-Z]/, /\d/, /[^A-Za-z0-9]/].filter((r) => r.test(contrasena)).length;
    fuerza = contrasena.length >= 20 ? 3 : contrasena.length >= 16 ? 2 : contrasena.length >= MINIMO ? 1 : 0;
    if (fuerza > 0 && clases >= 3) fuerza++;
    if (!valida) fuerza = Math.min(fuerza, 1);
    fuerza = Math.min(fuerza, 4);
  }
  const etiqueta = !contrasena ? '' : !valida ? 'No cumple' : ['Débil', 'Aceptable', 'Buena', 'Muy buena', 'Excelente'][fuerza]!;
  return { reglas, valida, fuerza, etiqueta };
}
