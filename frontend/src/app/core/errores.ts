import { HttpErrorResponse } from '@angular/common/http';

/** Error de la API ya traducido: mensaje general y errores por campo (ProblemDetail RFC 9457). */
export interface ErrorApi {
  status: number;
  mensaje: string;
  campos: Record<string, string>;
}

export function leerError(e: unknown): ErrorApi {
  if (e instanceof HttpErrorResponse) {
    if (e.status === 0) {
      return { status: 0, mensaje: 'No hay conexión con el servidor. Revise que el gateway esté levantado.', campos: {} };
    }
    const pd = e.error ?? {};
    const titulo = typeof pd.title === 'string' ? pd.title : '';
    const detalle = typeof pd.detail === 'string' ? pd.detail : e.message;
    return {
      status: e.status,
      mensaje: titulo && titulo !== detalle ? `${titulo}: ${detalle}` : detalle,
      campos: pd.errores ?? {},
    };
  }
  return { status: -1, mensaje: String(e), campos: {} };
}

/**
 * ¿Tiene sentido reintentar con el mismo transaccionId?
 * Sí ante fallos técnicos (sin respuesta, 5xx): la operación pudo aplicarse o no.
 * No ante 4xx: el servidor la rechazó y una nueva operación necesita un id nuevo.
 */
export function esReintentable(e: ErrorApi): boolean {
  return e.status === 0 || e.status >= 500;
}
