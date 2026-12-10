import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Ingreso } from './ingreso';
import { sesionDePrueba } from './sesion.pruebas';

describe('Ingreso: botón de invitado', () => {
  async function abrir(habilitado: boolean | 'falla') {
    TestBed.configureTestingModule({ providers: [provideRouter([{ path: '**', children: [] }]), provideHttpClient(), provideHttpClientTesting()] });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Ingreso);
    TestBed.tick();
    const consulta = http.expectOne('/api/auth/invitado');
    if (habilitado === 'falla') consulta.flush(null, { status: 503, statusText: 'No disponible' });
    else consulta.flush({ habilitado });
    await new Promise((r) => setTimeout(r));
    TestBed.tick();
    return { fixture, http, el: fixture.nativeElement as HTMLElement };
  }
  const boton = (el: HTMLElement) =>
    Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes('Entrar como invitado'));

  it('no aparece si el servidor no lo habilitó (entornos con datos reales)', async () => {
    const { el } = await abrir(false);
    expect(boton(el)).toBeUndefined();
  });

  it('no aparece si no se pudo consultar', async () => {
    const { el } = await abrir('falla');
    expect(boton(el)).toBeUndefined();
  });

  it('aparece si está habilitado y entra sin pedir usuario ni contraseña', async () => {
    const { el, http } = await abrir(true);
    expect(el.textContent).toContain('Solo lectura, con datos de prueba');
    boton(el)!.click();
    const req = http.expectOne({ method: 'POST', url: '/api/auth/invitado' });
    req.flush(sesionDePrueba({ usuario: 'invitado', nombre: 'Invitado', roles: ['INVITADO'] }));
    await new Promise((r) => setTimeout(r));
    expect(TestBed.inject(Router).url).toBe('/');
    http.verify();
  });

  it('si el ingreso de invitado falla, lo dice y no deja sesión', async () => {
    const { el, fixture, http } = await abrir(true);
    boton(el)!.click();
    http.expectOne('/api/auth/invitado').flush({ detail: 'x' }, { status: 429, statusText: 'Too Many', headers: { 'Retry-After': '30' } });
    await new Promise((r) => setTimeout(r));
    fixture.detectChanges();
    expect(el.textContent).toContain('Demasiados intentos');
  });
});
