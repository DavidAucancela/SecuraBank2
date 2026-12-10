import { TestBed } from '@angular/core/testing';
import { Tema } from './tema';

describe('Tema', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-tema');
  });

  it('aplica el tema elegido en <html> y lo recuerda', () => {
    const tema = TestBed.inject(Tema);
    tema.usar('oscuro');
    TestBed.tick();
    expect(document.documentElement.getAttribute('data-tema')).toBe('oscuro');
    expect(localStorage.getItem('securabank.tema')).toBe('oscuro');
    expect(tema.efectivo()).toBe('oscuro');
  });

  it('"sistema" quita el atributo para que mande la preferencia del sistema operativo', () => {
    const tema = TestBed.inject(Tema);
    tema.usar('claro');
    TestBed.tick();
    tema.usar('sistema');
    TestBed.tick();
    expect(document.documentElement.hasAttribute('data-tema')).toBe(false);
  });

  it('arranca con la preferencia guardada', () => {
    localStorage.setItem('securabank.tema', 'claro');
    expect(TestBed.inject(Tema).preferencia()).toBe('claro');
  });
});
