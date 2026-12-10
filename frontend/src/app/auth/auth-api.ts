import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API } from '../core/api';
import { Pagina } from '../core/modelos';
import { ContrasenaTemporal, EventoAcceso, SesionAbierta, TipoEvento, Usuario, UsuarioForm } from './modelos';
import { Politica } from './politica-contrasena';

/** Administración de usuarios (solo ADMIN). */
@Injectable({ providedIn: 'root' })
export class UsuariosApi {
  private http = inject(HttpClient);
  listar(page = 0, texto = '') {
    let params = new HttpParams().set('page', page).set('size', 20);
    if (texto.trim()) params = params.set('texto', texto.trim());
    return this.http.get<Pagina<Usuario>>(`${API}/usuarios`, { params });
  }
  crear(u: UsuarioForm) { return this.http.post<ContrasenaTemporal>(`${API}/usuarios`, u); }
  actualizar(id: number, u: Omit<UsuarioForm, 'usuario'>) { return this.http.put<Usuario>(`${API}/usuarios/${id}`, u); }
  inactivar(id: number) { return this.http.patch<Usuario>(`${API}/usuarios/${id}/inactivar`, {}); }
  activar(id: number) { return this.http.patch<Usuario>(`${API}/usuarios/${id}/activar`, {}); }
  desbloquear(id: number) { return this.http.patch<Usuario>(`${API}/usuarios/${id}/desbloquear`, {}); }
  restablecer(id: number) { return this.http.post<ContrasenaTemporal>(`${API}/usuarios/${id}/restablecer-contrasena`, {}); }
}

/** Bitácora de accesos (solo ADMIN). */
@Injectable({ providedIn: 'root' })
export class AccesosApi {
  private http = inject(HttpClient);
  listar(page = 0, usuario = '', tipo: TipoEvento | '' = '') {
    let params = new HttpParams().set('page', page).set('size', 50);
    if (usuario.trim()) params = params.set('usuario', usuario.trim());
    if (tipo) params = params.set('tipo', tipo);
    return this.http.get<Pagina<EventoAcceso>>(`${API}/accesos`, { params });
  }
}

/** Lo que cada usuario consulta de su propia cuenta. */
@Injectable({ providedIn: 'root' })
export class CuentaApi {
  private http = inject(HttpClient);
  politica() { return this.http.get<Politica>(`${API}/auth/politica-contrasena`); }
  sesiones() { return this.http.get<SesionAbierta[]>(`${API}/auth/sesiones`); }
  cerrarSesion(id: string) { return this.http.delete<void>(`${API}/auth/sesiones/${encodeURIComponent(id)}`); }
  cerrarOtras() { return this.http.delete<{ cerradas: number }>(`${API}/auth/sesiones`); }
}
