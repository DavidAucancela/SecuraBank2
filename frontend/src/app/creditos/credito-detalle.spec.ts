import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Sesion } from '../auth/sesion';
import { Credito } from '../core/modelos';
import { CreditoDetalle } from './credito-detalle';

const TABLA = { metodo: 'FRANCES', monto: 1000, tasaAnual: 12, plazoMeses: 12, cuotaMaxima: 90, totalInteres: 80, totalPagar: 1080, cuotas: [] };

function credito(parcial: Partial<Credito>): Credito {
  return {
    id: 7, socioId: 1, cuentaId: 1, producto: 'CONSUMO', monto: 1000, tasaAnual: 12, plazoMeses: 12, metodo: 'FRANCES',
    cuotaMaxima: 90, estado: 'SOLICITADO', cumpleReglas: true, evaluacion: [], motivoRechazo: null,
    fechaSolicitud: '2026-12-10T10:00:00Z', fechaResolucion: null, fechaDesembolso: null,
    solicitadoPor: 'asesor1', resueltoPor: null, desembolsadoPor: null, ...parcial,
  };
}

async function abrir(usuario: string, c: Credito, puedeOperar = true) {
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
      { provide: Sesion, useValue: { usuario: signal({ id: 1, usuario, nombre: usuario, roles: ['ASESOR'], debeCambiarContrasena: false }), puedeOperar: () => puedeOperar } },
    ],
  });
  const http = TestBed.inject(HttpTestingController);
  const fixture = TestBed.createComponent(CreditoDetalle);
  fixture.componentRef.setInput('id', '7');
  TestBed.tick();
  http.expectOne('/api/creditos/7').flush(c);
  http.expectOne('/api/creditos/7/tabla-amortizacion').flush(TABLA);
  http.expectOne('/api/creditos/7/cuotas').flush([]);
  http.expectOne('/api/creditos/7/pagos').flush([]);
  await fixture.whenStable();
  return fixture.nativeElement as HTMLElement;
}

const boton = (el: HTMLElement, texto: string) =>
  Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes(texto)) as HTMLButtonElement | undefined;

describe('Detalle del crédito: cuatro ojos y autoría', () => {
  it('a quien registró la solicitud no le deja aprobarla y le explica por qué', async () => {
    const el = await abrir('asesor1', credito({}));
    expect(boton(el, 'Aprobar')!.disabled).toBe(true);
    expect(el.textContent).toContain('Debe aprobarlo otra persona');
    expect(boton(el, 'Rechazar')!.disabled).toBe(false);   // retirar la propia solicitud sí se puede
  });

  it('otra persona sí puede aprobarla', async () => {
    const el = await abrir('admin', credito({}));
    expect(boton(el, 'Aprobar')!.disabled).toBe(false);
    expect(el.textContent).not.toContain('Debe aprobarlo otra persona');
  });

  it('en los créditos anteriores a la auditoría (sin solicitante) no se restringe', async () => {
    const el = await abrir('asesor1', credito({ solicitadoPor: null }));
    expect(boton(el, 'Aprobar')!.disabled).toBe(false);
  });

  it('el invitado ve el crédito pero no se le ofrece ninguna acción', async () => {
    const el = await abrir('invitado', credito({ solicitadoPor: 'asesor1' }), false);
    expect(boton(el, 'Aprobar')).toBeUndefined();
    expect(boton(el, 'Rechazar')).toBeUndefined();
    expect(el.textContent).toContain('CONSUMO');
  });

  it('el recorrido muestra quién hizo cada paso', async () => {
    const el = await abrir('admin', credito({
      estado: 'APROBADO', fechaResolucion: '2026-12-10T11:00:00Z', resueltoPor: 'admin',
    }));
    const pasos = el.querySelector('ol.pasos')!.textContent!;
    expect(pasos).toContain('por asesor1');
    expect(pasos).toContain('por admin');
  });
});
