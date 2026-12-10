import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Boton } from './boton';

@Component({
  imports: [Boton],
  template: `
    <button appBoton [disabled]="desactivado()" [cargando]="cargando()" (click)="clics = clics + 1">Guardar</button>
    <a appBoton href="#" [disabled]="desactivado()" (click)="clicsEnlace = clicsEnlace + 1">Ir</a>
  `,
})
class Anfitrion {
  desactivado = signal(false);
  cargando = signal(false);
  clics = 0;
  clicsEnlace = 0;
}

describe('Boton', () => {
  async function crear() {
    const fixture = TestBed.createComponent(Anfitrion);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    return { fixture, boton: el.querySelector('button')!, enlace: el.querySelector('a')! };
  }

  it('[disabled] de la plantilla deshabilita el botón nativo', async () => {
    const { fixture, boton } = await crear();
    expect(boton.disabled).toBe(false);
    fixture.componentInstance.desactivado.set(true);
    await fixture.whenStable();
    expect(boton.disabled).toBe(true);
  });

  it('mientras carga queda deshabilitado y anuncia aria-busy', async () => {
    const { fixture, boton } = await crear();
    fixture.componentInstance.cargando.set(true);
    await fixture.whenStable();
    expect(boton.disabled).toBe(true);
    expect(boton.getAttribute('aria-busy')).toBe('true');
    expect(boton.classList).toContain('cargando');
  });

  it('un enlace deshabilitado usa aria-disabled, sale del orden de tabulación y no reacciona al clic', async () => {
    const { fixture, enlace } = await crear();
    fixture.componentInstance.desactivado.set(true);
    await fixture.whenStable();
    expect(enlace.getAttribute('aria-disabled')).toBe('true');
    expect(enlace.getAttribute('tabindex')).toBe('-1');
    enlace.click();
    expect(fixture.componentInstance.clicsEnlace).toBe(0);
  });
});
