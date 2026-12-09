import { signal } from '@angular/core';
import { Observable } from 'rxjs';
import { ErrorApi, esReintentable, leerError } from './errores';

/**
 * Operación idempotente desde el cliente: genera el transaccionId una sola vez y lo reutiliza
 * en los reintentos mientras el resultado sea incierto (sin conexión o 5xx). Tras un éxito o un
 * rechazo definitivo (4xx) se descarta, y la siguiente operación lleva un id nuevo.
 */
export class Transaccion<T> {
  private id: string | null = null;
  readonly enCurso = signal(false);
  readonly error = signal<ErrorApi | null>(null);
  /** Hay un intento previo con resultado incierto: el próximo envío reutiliza su id. */
  readonly pendiente = signal(false);

  ejecutar(op: (transaccionId: string) => Observable<T>, ok: (r: T) => void, alFallar?: (e: ErrorApi) => void) {
    this.id ??= crypto.randomUUID();
    this.enCurso.set(true);
    this.error.set(null);
    op(this.id).subscribe({
      next: (r) => {
        this.reiniciar();
        ok(r);
      },
      error: (e) => {
        const err = leerError(e);
        this.error.set(err);
        this.enCurso.set(false);
        if (esReintentable(err)) this.pendiente.set(true);
        else this.reiniciar(false);
        alFallar?.(err);
      },
    });
  }

  private reiniciar(limpiarError = true) {
    this.id = null;
    this.pendiente.set(false);
    this.enCurso.set(false);
    if (limpiarError) this.error.set(null);
  }
}
