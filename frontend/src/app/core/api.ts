import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import {
  EvaluacionPrevia, ResumenCreditos, Credito, Cuenta, Cuota, EstadoCredito, EstadoSocio, Movimiento, Pagina, Pago, Producto,
  Simulacion, Socio, SocioForm, Solicitud, Tabla,
} from './modelos';

/** El frontend solo habla con el gateway: en desarrollo a través del proxy de ng serve (proxy.conf.json), así la cookie de sesión es del mismo origen. */
export const API = '/api';

function params(obj: Record<string, string | number | null | undefined>): HttpParams {
  let p = new HttpParams();
  for (const [k, v] of Object.entries(obj)) if (v !== null && v !== undefined && v !== '') p = p.set(k, v);
  return p;
}

@Injectable({ providedIn: 'root' })
export class SociosApi {
  private http = inject(HttpClient);
  listar(page = 0, estado?: EstadoSocio | '') {
    return this.http.get<Pagina<Socio>>(`${API}/socios`, { params: params({ page, size: 20, estado }) });
  }
  obtener(id: number) { return this.http.get<Socio>(`${API}/socios/${id}`); }
  porCedula(cedula: string) { return this.http.get<Socio>(`${API}/socios/cedula/${cedula}`); }
  crear(s: SocioForm) { return this.http.post<Socio>(`${API}/socios`, s); }
  actualizar(id: number, s: Omit<SocioForm, 'cedula'>) { return this.http.put<Socio>(`${API}/socios/${id}`, s); }
  inactivar(id: number) { return this.http.delete<void>(`${API}/socios/${id}`); }
  activar(id: number) { return this.http.patch<Socio>(`${API}/socios/${id}/activar`, {}); }
}

@Injectable({ providedIn: 'root' })
export class CuentasApi {
  private http = inject(HttpClient);
  porSocio(socioId: number) { return this.http.get<Cuenta[]>(`${API}/cuentas`, { params: params({ socioId }) }); }
  obtener(id: number) { return this.http.get<Cuenta>(`${API}/cuentas/${id}`); }
  abrir(socioId: number) { return this.http.post<Cuenta>(`${API}/cuentas`, { socioId }); }
  cerrar(id: number) { return this.http.patch<Cuenta>(`${API}/cuentas/${id}/cerrar`, {}); }
  operar(id: number, tipo: 'depositos' | 'retiros', transaccionId: string, monto: number, descripcion?: string) {
    return this.http.post<Movimiento>(`${API}/cuentas/${id}/${tipo}`, { transaccionId, monto, descripcion });
  }
  movimientos(id: number, page = 0) {
    return this.http.get<Pagina<Movimiento>>(`${API}/cuentas/${id}/movimientos`, { params: params({ page, size: 20 }) });
  }
}

@Injectable({ providedIn: 'root' })
export class CreditosApi {
  private http = inject(HttpClient);
  productos() { return this.http.get<Producto[]>(`${API}/productos`); }
  simular(s: Simulacion) { return this.http.post<Tabla>(`${API}/creditos/simulacion`, s); }
  solicitar(s: Solicitud) { return this.http.post<Credito>(`${API}/creditos`, s); }
  /** Evalúa las reglas sin registrar la solicitud. */
  evaluar(s: Solicitud) { return this.http.post<EvaluacionPrevia>(`${API}/creditos/evaluacion`, s); }
  resumen() { return this.http.get<ResumenCreditos>(`${API}/creditos/resumen`); }
  listar(page = 0, socioId?: number | null, estado?: EstadoCredito | '') {
    return this.http.get<Pagina<Credito>>(`${API}/creditos`, { params: params({ page, size: 20, socioId, estado }) });
  }
  obtener(id: number) { return this.http.get<Credito>(`${API}/creditos/${id}`); }
  tabla(id: number) { return this.http.get<Tabla>(`${API}/creditos/${id}/tabla-amortizacion`); }
  aprobar(id: number) { return this.http.patch<Credito>(`${API}/creditos/${id}/aprobar`, {}); }
  rechazar(id: number, motivo: string) { return this.http.patch<Credito>(`${API}/creditos/${id}/rechazar`, { motivo }); }
  desembolsar(id: number) { return this.http.patch<Credito>(`${API}/creditos/${id}/desembolsar`, {}); }
  cuotas(id: number) { return this.http.get<Cuota[]>(`${API}/creditos/${id}/cuotas`); }
  pagos(id: number) { return this.http.get<Pago[]>(`${API}/creditos/${id}/pagos`); }
  pagar(id: number, transaccionId: string) {
    return this.http.post<Pago>(`${API}/creditos/${id}/pagos`, { transaccionId });
  }
}
