import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Rol } from '../auth/modelos';
import { Sesion } from '../auth/sesion';
import { sesionDePrueba } from '../auth/sesion.pruebas';
import { Shell } from './shell';

async function montar(roles: Rol[] = ['ASESOR']) {
  await TestBed.configureTestingModule({
    imports: [Shell], providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
  }).compileComponents();
  const p = TestBed.inject(Sesion).ingresar('x', 'y');
  TestBed.inject(HttpTestingController).expectOne('/api/auth/login').flush(sesionDePrueba({ roles, nombre: 'María López' }));
  await p;
  const fixture = TestBed.createComponent(Shell);
  await fixture.whenStable();
  return { fixture, el: fixture.nativeElement as HTMLElement };
}

describe('Shell', () => {
  it('muestra la navegación principal, el usuario y el enlace para saltar al contenido', async () => {
    const { el } = await montar();
    const nav = el.querySelector('nav')!.textContent!;
    expect(nav).toContain('Socios');
    expect(nav).toContain('Créditos');
    expect(el.querySelector('a.saltar')?.getAttribute('href')).toBe('#contenido');
    expect(el.querySelector('main#contenido')).toBeTruthy();
    expect(el.querySelector('.usuario')?.getAttribute('aria-label')).toBe('Cuenta de María López');
    expect(el.querySelector('.usuario-rol')?.textContent).toBe('Asesor');
  });

  it('Administración solo aparece para ADMIN', async () => {
    const asesor = await montar(['ASESOR']);
    expect(asesor.el.querySelector('nav')!.textContent).not.toContain('Usuarios');
    TestBed.resetTestingModule();
    const admin = await montar(['ADMIN']);
    expect(admin.el.querySelector('nav')!.textContent).toContain('Usuarios');
    expect(admin.el.querySelector('nav')!.textContent).toContain('Bitácora de accesos');
  });

  it('contrae el menú lateral y lo recuerda', async () => {
    localStorage.clear();
    const { fixture, el } = await montar();
    const boton = el.querySelector<HTMLButtonElement>('button.plegar')!;
    expect(boton.getAttribute('aria-expanded')).toBe('true');
    boton.click();
    await fixture.whenStable();
    expect(boton.getAttribute('aria-expanded')).toBe('false');
    expect(localStorage.getItem('securabank.menu-compacto')).toBe('true');
  });
});
