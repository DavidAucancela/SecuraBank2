import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { autorizacion } from './autorizacion';
import { Sesion } from './sesion';
import { jwtDePrueba, sesionDePrueba } from './sesion.pruebas';

describe('Interceptor de autorización', () => {
  let http: HttpTestingController;
  let cliente: HttpClient;
  let sesion: Sesion;

  async function ingresar(token: string) {
    const p = sesion.ingresar('asesor1', 'x');
    http.expectOne('/api/auth/login').flush(sesionDePrueba({}, token));
    await p;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(withInterceptors([autorizacion])), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    cliente = TestBed.inject(HttpClient);
    sesion = TestBed.inject(Sesion);
  });
  afterEach(() => http.verify());

  it('agrega el token y X-Requested-With a la API; nunca el token a las rutas de sesión ni a otros sitios', async () => {
    const token = jwtDePrueba(600, 'a');
    await ingresar(token);

    void firstValueFrom(cliente.get('/api/socios'));
    const req = http.expectOne('/api/socios');
    expect(req.request.headers.get('Authorization')).toBe(`Bearer ${token}`);
    expect(req.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    req.flush([]);

    void sesion.renovar();
    const refresh = http.expectOne('/api/auth/refresh');
    expect(refresh.request.headers.has('Authorization')).toBe(false);
    expect(refresh.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    refresh.flush(sesionDePrueba());

    void firstValueFrom(cliente.get('https://otro.example/datos'));
    expect(http.expectOne('https://otro.example/datos').request.headers.has('Authorization')).toBe(false);
  });

  it('ante un 401 renueva una sola vez para todas las peticiones y las repite con el token nuevo', async () => {
    await ingresar(jwtDePrueba(600, 'viejo'));
    const nuevo = jwtDePrueba(600, 'nuevo');

    const a = firstValueFrom(cliente.get('/api/socios'));
    const b = firstValueFrom(cliente.get('/api/creditos'));
    http.expectOne('/api/socios').flush(null, { status: 401, statusText: 'Unauthorized' });
    http.expectOne('/api/creditos').flush(null, { status: 401, statusText: 'Unauthorized' });

    http.expectOne('/api/auth/refresh').flush(sesionDePrueba({}, nuevo));
    await Promise.resolve();
    await new Promise((r) => setTimeout(r));

    const repetidas = http.match((r) => r.url === '/api/socios' || r.url === '/api/creditos');
    expect(repetidas).toHaveLength(2);
    for (const r of repetidas) {
      expect(r.request.headers.get('Authorization')).toBe(`Bearer ${nuevo}`);
      r.flush({ ok: r.request.url });
    }
    expect(await a).toEqual({ ok: '/api/socios' });
    expect(await b).toEqual({ ok: '/api/creditos' });
  });

  it('si la sesión ya no es válida, vuelve al ingreso recordando la página y propaga el error', async () => {
    await ingresar(jwtDePrueba());
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    const peticion = firstValueFrom(cliente.get('/api/socios'));
    http.expectOne('/api/socios').flush(null, { status: 401, statusText: 'Unauthorized' });
    http.expectOne('/api/auth/refresh').flush(null, { status: 401, statusText: 'Unauthorized' });

    await expect(peticion).rejects.toMatchObject({ status: 401 });
    expect(sesion.autenticado()).toBe(false);
    expect(navegar).toHaveBeenCalledWith(['/ingresar'], expect.objectContaining({ queryParams: expect.objectContaining({ motivo: 'expirada' }) }));
  });

  it('si el token cambió mientras viajaba la petición, la repite con el nuevo sin renovar', async () => {
    await ingresar(jwtDePrueba(600, 'viejo'));
    const peticion = firstValueFrom(cliente.get('/api/socios'));
    const primera = http.expectOne('/api/socios');
    // Llega un token nuevo (otra petición u otra pestaña renovó)
    void sesion.renovar();
    const nuevo = jwtDePrueba(600, 'nuevo');
    http.expectOne('/api/auth/refresh').flush(sesionDePrueba({}, nuevo));
    await Promise.resolve();
    primera.flush(null, { status: 401, statusText: 'Unauthorized' });

    const repetida = http.expectOne('/api/socios');
    expect(repetida.request.headers.get('Authorization')).toBe(`Bearer ${nuevo}`);
    repetida.flush([1]);
    expect(await peticion).toEqual([1]);
    http.expectNone('/api/auth/refresh');
  });

  it('un 403 no intenta renovar: es falta de permiso, no de sesión', async () => {
    await ingresar(jwtDePrueba());
    const peticion = firstValueFrom(cliente.patch('/api/cuentas/1/cerrar', {}));
    http.expectOne('/api/cuentas/1/cerrar').flush({ title: 'Acceso denegado' }, { status: 403, statusText: 'Forbidden' });
    await expect(peticion).rejects.toMatchObject({ status: 403 });
    http.expectNone('/api/auth/refresh');
  });
});
