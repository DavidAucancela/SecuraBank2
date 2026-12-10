import { TestBed } from '@angular/core/testing';
import { Avisos } from './avisos';

describe('Avisos', () => {
  let avisos: Avisos;
  beforeEach(() => {
    vi.useFakeTimers();
    avisos = TestBed.inject(Avisos);
  });
  afterEach(() => vi.useRealTimers());

  it('los de éxito se cierran solos y los errores duran más', () => {
    avisos.exito('Listo');
    avisos.error('Falló');
    vi.advanceTimersByTime(4000);
    expect(avisos.lista().map((a) => a.titulo)).toEqual(['Falló']);
    vi.advanceTimersByTime(5000);
    expect(avisos.lista()).toEqual([]);
  });

  it('muestra como máximo cuatro a la vez', () => {
    for (let i = 1; i <= 6; i++) avisos.info(`Aviso ${i}`);
    expect(avisos.lista().map((a) => a.titulo)).toEqual(['Aviso 3', 'Aviso 4', 'Aviso 5', 'Aviso 6']);
  });

  it('no se cierra mientras está en pausa (puntero o foco encima)', () => {
    const id = avisos.exito('Leyendo');
    avisos.pausar(id);
    vi.advanceTimersByTime(60_000);
    expect(avisos.lista()).toHaveLength(1);
    avisos.reanudar(avisos.lista()[0]);
    vi.advanceTimersByTime(4000);
    expect(avisos.lista()).toHaveLength(0);
  });
});
