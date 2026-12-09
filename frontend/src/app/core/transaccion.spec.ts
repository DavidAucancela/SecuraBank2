import { HttpErrorResponse } from '@angular/common/http';
import { Observable, of, throwError } from 'rxjs';
import { Transaccion } from './transaccion';

const falla = (status: number) => throwError(() => new HttpErrorResponse({ status, error: { title: 'X', detail: 'y' } }));

describe('Transaccion', () => {
  it('reutiliza el mismo id tras un fallo técnico y lo renueva tras el éxito', () => {
    const tx = new Transaccion<string>();
    const ids: string[] = [];
    const respuestas: Observable<string>[] = [falla(503), falla(0), of('ok'), of('ok')];
    const op = (id: string) => { ids.push(id); return respuestas.shift()!; };

    tx.ejecutar(op, () => {});
    expect(tx.pendiente()).toBe(true);
    tx.ejecutar(op, () => {});
    let resultado = '';
    tx.ejecutar(op, (r) => (resultado = r));
    expect(resultado).toBe('ok');
    expect(tx.pendiente()).toBe(false);
    tx.ejecutar(op, () => {});

    expect(ids[0]).toBe(ids[1]);
    expect(ids[1]).toBe(ids[2]);
    expect(ids[3]).not.toBe(ids[2]);
  });

  it('descarta el id tras un rechazo definitivo (4xx) y conserva el error', () => {
    const tx = new Transaccion<string>();
    const ids: string[] = [];
    const respuestas = [falla(422), of('ok')];
    const op = (id: string) => { ids.push(id); return respuestas.shift()!; };
    let fallo = 0;

    tx.ejecutar(op, () => {}, () => fallo++);
    expect(fallo).toBe(1);
    expect(tx.pendiente()).toBe(false);
    expect(tx.error()?.status).toBe(422);
    tx.ejecutar(op, () => {});
    expect(ids[1]).not.toBe(ids[0]);
  });
});
