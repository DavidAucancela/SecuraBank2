import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Sesion, vigenciaMs } from './sesion';
import { jwtDePrueba, sesionDePrueba } from './sesion.pruebas';

describe('Sesion', () => {
  let sesion: Sesion;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    sesion = TestBed.inject(Sesion);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('al ingresar guarda el token solo en memoria y expone el usuario y sus roles', async () => {
    const promesa = sesion.ingresar('admin', 'una frase larga cualquiera');
    const req = http.expectOne('/api/auth/login');
    expect(req.request.body).toEqual({ usuario: 'admin', contrasena: 'una frase larga cualquiera' });
    req.flush(sesionDePrueba({ usuario: 'admin', roles: ['ADMIN'] }));
    await promesa;

    expect(sesion.autenticado()).toBe(true);
    expect(sesion.esAdmin()).toBe(true);
    expect(sesion.tieneRol('ASESOR')).toBe(false);
    expect(sesion.token()).toContain('.');
    expect(JSON.stringify({ ...localStorage })).not.toContain(sesion.token()!);
  });

  it('varias renovaciones simultáneas comparten una sola llamada (la rotación no las confunde con un robo)', async () => {
    const a = sesion.renovar();
    const b = sesion.renovar();
    http.expectOne('/api/auth/refresh').flush(sesionDePrueba());
    expect(await a).toBe('ok');
    expect(await b).toBe('ok');
    expect(sesion.autenticado()).toBe(true);
  });

  it('renovación rechazada (401) → expirada y sin sesión; sin conexión → la sesión se conserva', async () => {
    const ingreso = sesion.ingresar('asesor1', 'x');
    http.expectOne('/api/auth/login').flush(sesionDePrueba());
    await ingreso;

    const sinRed = sesion.renovar();
    http.expectOne('/api/auth/refresh').error(new ProgressEvent('error'));
    expect(await sinRed).toBe('sin-conexion');
    expect(sesion.autenticado()).toBe(true);

    const rechazada = sesion.renovar();
    http.expectOne('/api/auth/refresh').flush({ title: 'Sesión inválida' }, { status: 401, statusText: 'Unauthorized' });
    expect(await rechazada).toBe('expirada');
    expect(sesion.autenticado()).toBe(false);
  });

  it('al salir limpia la sesión, vuelve al ingreso y avisa al servidor', async () => {
    const ingreso = sesion.ingresar('asesor1', 'x');
    http.expectOne('/api/auth/login').flush(sesionDePrueba());
    await ingreso;
    const router = TestBed.inject(Router);
    const navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    const salida = sesion.salir('inactividad');
    expect(sesion.autenticado()).toBe(false);
    await Promise.resolve();
    http.expectOne('/api/auth/logout').flush(null, { status: 204, statusText: 'No Content' });
    await salida;
    expect(navegar).toHaveBeenCalledWith(['/ingresar'], { queryParams: { motivo: 'inactividad' } });
  });

  it('calcula la vigencia con los claims del token, no con el reloj del equipo', () => {
    expect(vigenciaMs(jwtDePrueba(600))).toBe(600_000);
    expect(vigenciaMs('no-es-un-jwt')).toBe(300_000);
  });
});
