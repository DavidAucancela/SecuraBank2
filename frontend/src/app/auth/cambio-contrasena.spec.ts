import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { CambioContrasena } from './cambio-contrasena';
import { Sesion } from './sesion';
import { sesionDePrueba } from './sesion.pruebas';

const POLITICA = { minimo: 12, maximo: 128, minimoDistintos: 5, previsibles: ['cooperativa'] };

async function montar() {
  TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
  const http = TestBed.inject(HttpTestingController);
  const sesion = TestBed.inject(Sesion);
  const p = sesion.ingresar('asesor1', 'x');
  http.expectOne('/api/auth/login').flush(sesionDePrueba());
  await p;
  const fixture = TestBed.createComponent(CambioContrasena);
  TestBed.tick();
  http.expectOne('/api/auth/politica-contrasena').flush(POLITICA);
  await fixture.whenStable();
  const el = fixture.nativeElement as HTMLElement;
  const [actual, nueva, confirmacion] = Array.from(el.querySelectorAll<HTMLInputElement>('input'));
  const escribir = (i: HTMLInputElement, v: string) => { i.value = v; i.dispatchEvent(new Event('input')); };
  escribir(actual!, 'no-es-la-actual');
  escribir(nueva!, 'tres tigres comen trigo 9');
  escribir(confirmacion!, 'tres tigres comen trigo 9');
  await fixture.whenStable();
  return { http, sesion, fixture, el, enviar: () => el.querySelector('form')!.dispatchEvent(new Event('submit')) };
}

describe('Cambio de contraseña', () => {
  it('muestra las reglas que publica el servidor', async () => {
    const { el } = await montar();
    expect(el.querySelector('app-medidor-contrasena')?.textContent).toContain('Al menos 12 caracteres');
  });

  it('muestra junto al campo cuántos intentos quedan', async () => {
    const { http, fixture, el, enviar } = await montar();
    enviar();
    await fixture.whenStable();
    http.expectOne('/api/auth/contrasena').flush(
      { title: 'Datos inválidos', errores: { actual: 'La contraseña actual no es correcta. Le quedan 3 intentos antes de que la cuenta se bloquee' } },
      { status: 400, statusText: 'Bad Request' });
    await new Promise((r) => setTimeout(r));
    await fixture.whenStable();
    expect(el.textContent).toContain('Le quedan 3 intentos');
  });

  it('si el servidor bloquea la cuenta (423), cierra la sesión y lo explica en el ingreso', async () => {
    const { http, sesion, fixture, enviar } = await montar();
    const salir = vi.spyOn(sesion, 'salir').mockResolvedValue();
    enviar();
    await fixture.whenStable();
    http.expectOne('/api/auth/contrasena').flush({ title: 'Cuenta bloqueada', minutos: 15 }, { status: 423, statusText: 'Locked' });
    await fixture.whenStable();
    await new Promise((r) => setTimeout(r));
    expect(salir).toHaveBeenCalledWith('bloqueada');
  });
});
