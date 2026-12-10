import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Shell } from './shell';

describe('Shell', () => {
  it('muestra la navegación principal y el enlace para saltar al contenido', async () => {
    await TestBed.configureTestingModule({ imports: [Shell], providers: [provideRouter([])] }).compileComponents();
    const fixture = TestBed.createComponent(Shell);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    const nav = el.querySelector('nav')!.textContent!;
    expect(nav).toContain('Socios');
    expect(nav).toContain('Créditos');
    expect(el.querySelector('a.saltar')?.getAttribute('href')).toBe('#contenido');
    expect(el.querySelector('main#contenido')).toBeTruthy();
  });

  it('contrae el menú lateral y lo recuerda', async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({ imports: [Shell], providers: [provideRouter([])] }).compileComponents();
    const fixture = TestBed.createComponent(Shell);
    await fixture.whenStable();
    const boton = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('button.plegar')!;
    expect(boton.getAttribute('aria-expanded')).toBe('true');
    boton.click();
    await fixture.whenStable();
    expect(boton.getAttribute('aria-expanded')).toBe('false');
    expect(localStorage.getItem('securabank.menu-compacto')).toBe('true');
  });
});
