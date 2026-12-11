import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { CANAL_SESION, Sesion, vigenciaMs } from './sesion';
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

  it('el invitado entra sin credenciales, solo puede consultar y el botón depende de lo que habilite el servidor', async () => {
    const disponible = sesion.invitadoDisponible();
    http.expectOne({ method: 'GET', url: '/api/auth/invitado' }).flush({ habilitado: true });
    expect(await disponible).toBe(true);

    const apagado = sesion.invitadoDisponible();
    http.expectOne('/api/auth/invitado').flush(null, { status: 500, statusText: 'Error' });
    expect(await apagado).toBe(false);   // ante un fallo, no se ofrece

    const entrada = sesion.ingresarInvitado();
    const req = http.expectOne({ method: 'POST', url: '/api/auth/invitado' });
    expect(req.request.body).toBeNull();   // sin usuario ni contraseña
    req.flush(sesionDePrueba({ usuario: 'invitado', nombre: 'Invitado', roles: ['INVITADO'] }));
    await entrada;
    expect(sesion.esInvitado()).toBe(true);
    expect(sesion.puedeOperar()).toBe(false);
    expect(sesion.esAdmin()).toBe(false);
  });

  it('un asesor y un administrador sí pueden operar', async () => {
    const p = sesion.ingresar('x', 'y');
    http.expectOne('/api/auth/login').flush(sesionDePrueba({ roles: ['ASESOR'] }));
    await p;
    expect(sesion.puedeOperar()).toBe(true);
    expect(sesion.esInvitado()).toBe(false);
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

  describe('entre pestañas', () => {
    let otraPestana: BroadcastChannel;
    const recibidos: unknown[] = [];
    const esperar = () => new Promise((r) => setTimeout(r, 20));
    beforeEach(() => {
      recibidos.length = 0;
      otraPestana = new BroadcastChannel(CANAL_SESION);
      otraPestana.onmessage = (e) => recibidos.push(e.data);
    });
    afterEach(() => otraPestana.close());

    it('al ingresar o renovar pasa el token a las demás pestañas', async () => {
      const p = sesion.ingresar('asesor1', 'x');
      http.expectOne('/api/auth/login').flush(sesionDePrueba());
      await p;
      await esperar();
      expect(recibidos).toEqual([expect.objectContaining({ tipo: 'sesion', token: sesion.token() })]);
    });

    it('si otra pestaña ingresa, esta entra sin pedir la contraseña y va a la página que tenía pendiente', async () => {
      const router = TestBed.inject(Router);
      vi.spyOn(router, 'url', 'get').mockReturnValue('/ingresar?volver=%2Fcreditos');
      const navegar = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
      const respuesta = sesionDePrueba();
      otraPestana.postMessage({ tipo: 'sesion', token: respuesta.accessToken, usuario: respuesta.usuario });
      await esperar();
      expect(sesion.autenticado()).toBe(true);
      expect(navegar).toHaveBeenCalledWith('/creditos');
    });

    it('si otra pestaña sale, esta también', async () => {
      const p = sesion.ingresar('asesor1', 'x');
      http.expectOne('/api/auth/login').flush(sesionDePrueba());
      await p;
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      otraPestana.postMessage({ tipo: 'salida', motivo: 'inactividad' });
      await esperar();
      expect(sesion.autenticado()).toBe(false);
      expect(navegar).toHaveBeenCalledWith(['/ingresar'], { queryParams: { motivo: 'inactividad' } });
    });

    it('si otra pestaña renovó mientras esta esperaba el candado, no vuelve a renovar', async () => {
      const p = sesion.ingresar('asesor1', 'x');
      http.expectOne('/api/auth/login').flush(sesionDePrueba());
      await p;
      // Web Locks simulado: el candado lo tiene otra pestaña durante 30 ms
      const locks = { request: async (_n: string, fn: () => Promise<unknown>) => { await new Promise((r) => setTimeout(r, 30)); return fn(); } };
      Object.defineProperty(navigator, 'locks', { value: locks, configurable: true });
      try {
        const renovacion = sesion.renovar();
        const respuesta = sesionDePrueba({}, jwtDePrueba(600, 'de-la-otra'));
        otraPestana.postMessage({ tipo: 'sesion', token: respuesta.accessToken, usuario: respuesta.usuario });

        expect(await renovacion).toBe('ok');
        http.expectNone('/api/auth/refresh');
        expect(sesion.token()).toBe(respuesta.accessToken);
      } finally {
        delete (navigator as { locks?: unknown }).locks;
      }
    });
  });

  it('calcula la vigencia con los claims del token, no con el reloj del equipo', () => {
    expect(vigenciaMs(jwtDePrueba(600))).toBe(600_000);
    expect(vigenciaMs('no-es-un-jwt')).toBe(300_000);
  });
});
