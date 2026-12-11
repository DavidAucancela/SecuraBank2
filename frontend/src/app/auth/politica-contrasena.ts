/**
 * Evalúa la nueva contraseña mientras se escribe. Los parámetros vienen del servidor
 * (GET /api/auth/politica-contrasena, PoliticaContrasena.java): aquí no se repiten. El servidor sigue siendo quien decide.
 */
export interface Politica {
  minimo: number;
  maximo: number;
  minimoDistintos: number;
  previsibles: string[];
}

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

export function evaluarContrasena(contrasena: string, usuario: string, politica: Politica): Evaluacion {
  const minusculas = contrasena.toLowerCase();
  const distintos = new Set(contrasena).size;
  const hay = contrasena.length > 0;
  const previsible = politica.previsibles.find((p) => minusculas.includes(p));
  const reglas: Regla[] = [
    contrasena.length > politica.maximo
      ? { texto: `Como máximo ${politica.maximo} caracteres`, cumple: false }
      : { texto: `Al menos ${politica.minimo} caracteres`, cumple: contrasena.length >= politica.minimo },
    { texto: 'No contiene su nombre de usuario', cumple: hay && (!usuario || !minusculas.includes(usuario.toLowerCase())) },
    { texto: `Al menos ${politica.minimoDistintos} caracteres distintos`, cumple: distintos >= politica.minimoDistintos },
    { texto: previsible ? `Sin palabras previsibles (contiene «${previsible}»)` : 'Sin palabras previsibles', cumple: hay && !previsible },
  ];
  const valida = reglas.every((r) => r.cumple);

  // Longitud ante todo (NIST); la variedad suma un poco
  let fuerza = 0;
  if (hay) {
    const clases = [/[a-z]/, /[A-Z]/, /\d/, /[^A-Za-z0-9]/].filter((r) => r.test(contrasena)).length;
    const m = politica.minimo;
    fuerza = contrasena.length >= m + 8 ? 3 : contrasena.length >= m + 4 ? 2 : contrasena.length >= m ? 1 : 0;
    if (fuerza > 0 && clases >= 3) fuerza++;
    if (!valida) fuerza = Math.min(fuerza, 1);
    fuerza = Math.min(fuerza, 4);
  }
  const etiqueta = !hay ? '' : !valida ? 'No cumple' : ['Débil', 'Aceptable', 'Buena', 'Muy buena', 'Excelente'][fuerza]!;
  return { reglas, valida, fuerza, etiqueta };
}
