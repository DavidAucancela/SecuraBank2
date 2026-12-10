import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AVISO_MS, CANAL_ACTIVIDAD, Inactividad, LIMITE_INACTIVIDAD_MS } from './inactividad';
import { Sesion } from './sesion';
import { sesionDePrueba } from './sesion.pruebas';

const dialogo = () => document.querySelector<HTMLElement>('[role="alertdialog"]');

describe('Cierre por inactividad', () => {
  let sesion: Sesion;
  let inactividad: Inactividad;

  beforeEach(async () => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    sesion = TestBed.inject(Sesion);
    const p = sesion.ingresar('asesor1', 'x');
    TestBed.inject(HttpTestingController).expectOne('/api/auth/login').flush(sesionDePrueba());
    await p;
    vi.useFakeTimers();
    inactividad = TestBed.inject(Inactividad);
    inactividad.iniciar();
  });

  afterEach(() => {
    inactividad.detener();
    vi.useRealTimers();
    document.querySelectorAll('.cdk-overlay-container').forEach((n) => (n.innerHTML = ''));
  });

  it('avisa un minuto antes del límite y "Seguir conectado" mantiene la sesión', async () => {
    const renovar = vi.spyOn(sesion, 'renovar').mockResolvedValue('ok');
    vi.advanceTimersByTime(LIMITE_INACTIVIDAD_MS - AVISO_MS - 10_000);
    expect(dialogo()).toBeNull();

    vi.advanceTimersByTime(15_000);
    TestBed.tick();
    const d = dialogo()!;
    expect(d).not.toBeNull();
    expect(document.getElementById(d.getAttribute('aria-labelledby')!)?.textContent).toBe('¿Sigue ahí?');
    expect(d.textContent).toContain('s');

    Array.from(d.querySelectorAll('button')).find((b) => b.textContent!.includes('Seguir'))!.click();
    expect(renovar).toHaveBeenCalled();
  });

  it('si nadie responde, cierra la sesión por inactividad', () => {
    const salir = vi.spyOn(sesion, 'salir').mockResolvedValue();
    vi.advanceTimersByTime(LIMITE_INACTIVIDAD_MS - AVISO_MS + 5_000);
    TestBed.tick();
    expect(dialogo()).not.toBeNull();
    vi.advanceTimersByTime(AVISO_MS + 1_000);
    expect(salir).toHaveBeenCalledWith('inactividad');
  });

  it('cualquier tecla o clic reinicia la cuenta', () => {
    vi.advanceTimersByTime(LIMITE_INACTIVIDAD_MS - AVISO_MS - 30_000);
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'a' }));
    vi.advanceTimersByTime(60_000);
    TestBed.tick();
    expect(dialogo()).toBeNull();
  });

  it('detener (p. ej. al salir del shell) cierra el aviso sin disparar otra salida', () => {
    const salir = vi.spyOn(sesion, 'salir').mockResolvedValue();
    vi.advanceTimersByTime(LIMITE_INACTIVIDAD_MS - AVISO_MS + 5_000);
    TestBed.tick();
    expect(dialogo()).not.toBeNull();
    inactividad.detener();
    expect(salir).not.toHaveBeenCalled();
  });
});

describe('Inactividad entre pestañas', () => {
  it('la actividad en otra pestaña cierra el aviso y reinicia la cuenta', async () => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    const sesion = TestBed.inject(Sesion);
    const p = sesion.ingresar('asesor1', 'x');
    TestBed.inject(HttpTestingController).expectOne('/api/auth/login').flush(sesionDePrueba());
    await p;
    const salir = vi.spyOn(sesion, 'salir').mockResolvedValue();
    const inactividad = TestBed.inject(Inactividad);
    const otra = new BroadcastChannel(CANAL_ACTIVIDAD);
    const t0 = Date.now();
    const reloj = vi.spyOn(Date, 'now');
    try {
      inactividad.iniciar();
      reloj.mockReturnValue(t0 + LIMITE_INACTIVIDAD_MS - AVISO_MS + 1_000);
      inactividad.revisar();
      TestBed.tick();
      expect(dialogo()).not.toBeNull();

      otra.postMessage('actividad');
      await new Promise((r) => setTimeout(r, 20));
      TestBed.tick();
      expect(dialogo()).toBeNull();
      expect(salir).not.toHaveBeenCalled();
    } finally {
      reloj.mockRestore();
      otra.close();
      inactividad.detener();
      document.querySelectorAll('.cdk-overlay-container').forEach((n) => (n.innerHTML = ''));
    }
  });
});
