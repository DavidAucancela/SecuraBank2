import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { SesionAbierta } from './modelos';
import { Sesiones } from './sesiones';

const CHROME_MAC = 'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/157.0.0.0 Safari/537.36';
const SAFARI_IPHONE = 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1';

function sesion(id: string, agente: string, actual: boolean): SesionAbierta {
  const ahora = new Date().toISOString();
  return { id, iniciada: ahora, ultimaActividad: ahora, expiraEn: ahora, ip: '10.0.0.5', agente, actual };
}

describe('Sesiones abiertas', () => {
  it('marca este equipo, resume el navegador y cierra la sesión de otro equipo', async () => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Sesiones);
    TestBed.tick();
    http.expectOne('/api/auth/sesiones').flush([sesion('a', CHROME_MAC, true), sesion('b', SAFARI_IPHONE, false)]);
    await fixture.whenStable();

    const el = fixture.nativeElement as HTMLElement;
    const filas = Array.from(el.querySelectorAll('li.sesion'));
    expect(filas).toHaveLength(2);
    expect(filas[0]!.textContent).toContain('Chrome 157 · macOS');
    expect(filas[0]!.textContent).toContain('Este equipo');
    expect(filas[0]!.querySelector('button')).toBeNull();
    expect(filas[1]!.textContent).toContain('Safari 18 · iOS');

    filas[1]!.querySelector('button')!.click();
    const cierre = http.expectOne('/api/auth/sesiones/b');
    expect(cierre.request.method).toBe('DELETE');
    cierre.flush(null, { status: 204, statusText: 'No Content' });
    // whenStable esperaría también la recarga pendiente (HttpClient la cuenta como tarea): basta con un ciclo
    await new Promise((r) => setTimeout(r));
    http.expectOne('/api/auth/sesiones').flush([sesion('a', CHROME_MAC, true)]);
    await fixture.whenStable();
    expect(el.querySelectorAll('li.sesion')).toHaveLength(1);
    http.verify();
  });
});
