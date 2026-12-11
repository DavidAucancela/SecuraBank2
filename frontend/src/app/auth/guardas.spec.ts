import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { conRol, conSesion, rutaSegura, soloAutenticado, soloOperadores, soloSinSesion } from './guardas';
import { UsuarioSesion } from './modelos';
import { Sesion } from './sesion';
import { sesionDePrueba } from './sesion.pruebas';

@Component({ template: 'pagina' })
class Pagina {}

describe('Guardas de rutas', () => {
  async function preparar(usuario: Partial<UsuarioSesion> | null) {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(),
        provideRouter([
          { path: 'ingresar', canMatch: [soloSinSesion], component: Pagina },
          { path: 'cambiar-contrasena', canActivate: [conSesion], component: Pagina },
          {
            path: '', canActivateChild: [soloAutenticado],
            children: [
              { path: 'socios', component: Pagina },
              { path: 'socios/nuevo', canActivate: [soloOperadores], component: Pagina },
              { path: 'admin', canMatch: [conRol('ADMIN')], children: [{ path: 'usuarios', component: Pagina }] },
              { path: 'sin-permiso', component: Pagina },
              { path: '', component: Pagina },
            ],
          },
        ]),
      ],
    });
    if (usuario) {
      const p = TestBed.inject(Sesion).ingresar('x', 'y');
      TestBed.inject(HttpTestingController).expectOne('/api/auth/login').flush(sesionDePrueba(usuario));
      await p;
    }
    const harness = await RouterTestingHarness.create();
    const router = TestBed.inject(Router);
    return { ir: async (url: string) => { await harness.navigateByUrl(url); return router.url; } };
  }

  it('sin sesión lleva al ingreso con la página de destino (también desde una ruta con rol)', async () => {
    const { ir } = await preparar(null);
    expect(await ir('/socios')).toBe('/ingresar?volver=%2Fsocios');
    expect(await ir('/admin/usuarios')).toBe('/ingresar?volver=%2Fadmin%2Fusuarios');
    expect(await ir('/cambiar-contrasena')).toBe('/ingresar');
  });

  it('con contraseña temporal solo deja cambiarla', async () => {
    const { ir } = await preparar({ debeCambiarContrasena: true, roles: ['ADMIN'] });
    expect(await ir('/socios')).toBe('/cambiar-contrasena?volver=%2Fsocios');
    expect(await ir('/cambiar-contrasena')).toBe('/cambiar-contrasena');
  });

  it('el asesor no entra a administración; el administrador sí', async () => {
    const asesor = await preparar({ roles: ['ASESOR'] });
    expect(await asesor.ir('/admin/usuarios')).toBe('/sin-permiso');
    expect(await asesor.ir('/socios')).toBe('/socios');
    expect(await asesor.ir('/ingresar')).toBe('/');
  });

  it('el administrador entra a administración', async () => {
    const admin = await preparar({ roles: ['ADMIN'] });
    expect(await admin.ir('/admin/usuarios')).toBe('/admin/usuarios');
  });

  it('el invitado consulta pero no entra a las pantallas que escriben ni a administración', async () => {
    const invitado = await preparar({ roles: ['INVITADO'] });
    expect(await invitado.ir('/socios')).toBe('/socios');
    expect(await invitado.ir('/socios/nuevo')).toBe('/sin-permiso');
    expect(await invitado.ir('/admin/usuarios')).toBe('/sin-permiso');
  });

  it('el asesor sí entra a las pantallas de alta y edición', async () => {
    const asesor = await preparar({ roles: ['ASESOR'] });
    expect(await asesor.ir('/socios/nuevo')).toBe('/socios/nuevo');
  });

  it('?volver= solo acepta rutas internas', () => {
    expect(rutaSegura('/creditos/3')).toBe('/creditos/3');
    expect(rutaSegura('https://malicioso.example')).toBe('/');
    expect(rutaSegura('//malicioso.example')).toBe('/');
    expect(rutaSegura('/\\malicioso.example')).toBe('/');
    expect(rutaSegura(undefined)).toBe('/');
  });
});
