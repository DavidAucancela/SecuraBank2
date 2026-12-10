import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom, timeout } from 'rxjs';
import { API } from '../core/api';
import { Rol, SesionResponse, UsuarioSesion } from './modelos';
import { rutaSegura } from './ruta-segura';

export type ResultadoRenovacion = 'ok' | 'expirada' | 'sin-conexion';
export type MotivoSalida = 'expirada' | 'inactividad' | 'salida' | 'bloqueada';

interface Estado {
  token: string;
  usuario: UsuarioSesion;
}

/** Mensajes entre pestañas del mismo navegador (mismo origen). */
type Mensaje =
  | { tipo: 'sesion'; token: string; usuario: UsuarioSesion }
  | { tipo: 'salida'; motivo: MotivoSalida };

/** Con este margen se renueva antes de que venza el token de acceso. */
const ANTICIPO_MS = 60_000;
export const CANAL_SESION = 'securabank.sesion';
const CANDADO_RENOVACION = 'securabank.renovacion';

/**
 * Sesión del usuario. El token de acceso vive solo en memoria (nunca en localStorage: un script inyectado no
 * podría robarlo de ahí). La sesión sobrevive a recargar la página gracias a la cookie httpOnly de renovación.
 *
 * Varias pestañas comparten la cookie, así que se coordinan: la que renueva (una a la vez, con Web Locks)
 * pasa el token nuevo a las demás por BroadcastChannel; ingresar o salir en una se refleja en todas.
 */
@Injectable({ providedIn: 'root' })
export class Sesion {
  private http = inject(HttpClient);
  private router = inject(Router);

  private estado = signal<Estado | null>(null);
  private renovacion: Promise<ResultadoRenovacion> | null = null;
  private temporizador?: ReturnType<typeof setTimeout>;
  /** Cuenta los tokens recibidos (propios o de otra pestaña): si cambia mientras se espera el candado, otra renovó. */
  private version = 0;
  private canal = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel(CANAL_SESION);

  readonly usuario = computed(() => this.estado()?.usuario ?? null);
  readonly autenticado = computed(() => this.estado() !== null);
  readonly debeCambiarContrasena = computed(() => this.usuario()?.debeCambiarContrasena ?? false);
  readonly esAdmin = computed(() => this.usuario()?.roles.includes('ADMIN') ?? false);
  /** Cuenta de demostración: solo consulta. */
  readonly esInvitado = computed(() => this.usuario()?.roles.includes('INVITADO') ?? false);
  /** Puede registrar y modificar (ADMIN o ASESOR). El servidor lo exige igual; esto solo evita ofrecer lo que fallaría. */
  readonly puedeOperar = computed(() => this.tieneRol('ADMIN', 'ASESOR'));

  constructor() {
    if (this.canal) this.canal.onmessage = (e: MessageEvent<Mensaje>) => this.recibir(e.data);
    inject(DestroyRef).onDestroy(() => {
      clearTimeout(this.temporizador);
      this.canal?.close();
    });
  }

  token(): string | null {
    return this.estado()?.token ?? null;
  }

  tieneRol(...roles: Rol[]): boolean {
    const propios = this.usuario()?.roles ?? [];
    return roles.some((r) => propios.includes(r));
  }

  /** Al arrancar: si el navegador conserva la cookie de sesión, la recupera sin pedir la contraseña. */
  async restaurar(): Promise<void> {
    await this.renovar();
  }

  async ingresar(usuario: string, contrasena: string): Promise<UsuarioSesion> {
    const r = await firstValueFrom(this.http.post<SesionResponse>(`${API}/auth/login`, { usuario, contrasena }));
    this.aplicar(r.accessToken, r.usuario);
    return r.usuario;
  }

  /** ¿Muestra el botón de invitado? Solo si el servidor lo habilitó (entornos de demostración). */
  async invitadoDisponible(): Promise<boolean> {
    try {
      return (await firstValueFrom(this.http.get<{ habilitado: boolean }>(`${API}/auth/invitado`).pipe(timeout(5_000)))).habilitado;
    } catch {
      return false;
    }
  }

  /** Entra como invitado (solo lectura, sesión corta), sin credenciales. */
  async ingresarInvitado(): Promise<UsuarioSesion> {
    const r = await firstValueFrom(this.http.post<SesionResponse>(`${API}/auth/invitado`, null));
    this.aplicar(r.accessToken, r.usuario);
    return r.usuario;
  }

  /**
   * Nuevo token de acceso con la cookie de renovación. Si varias peticiones lo piden a la vez (p. ej. varios 401
   * simultáneos) comparten la misma llamada; entre pestañas, el candado hace que renueve una sola y las demás
   * reciban su token. Con rotación, dos renovaciones paralelas parecerían un robo.
   */
  renovar(): Promise<ResultadoRenovacion> {
    const version = this.version;
    this.renovacion ??= conCandado(CANDADO_RENOVACION, () => this.renovarAhora(version))
      .finally(() => (this.renovacion = null));
    return this.renovacion;
  }

  /** Cambia la contraseña; el servidor cierra las demás sesiones y devuelve una nueva con todos los roles. */
  async cambiarContrasena(actual: string, nueva: string): Promise<void> {
    const r = await firstValueFrom(this.http.put<SesionResponse>(`${API}/auth/contrasena`, { actual, nueva }));
    this.aplicar(r.accessToken, r.usuario);
  }

  async salir(motivo: MotivoSalida = 'salida'): Promise<void> {
    this.limpiar();
    this.difundir({ tipo: 'salida', motivo });
    await this.router.navigate(['/ingresar'], { queryParams: { motivo } });
    try {
      await firstValueFrom(this.http.post(`${API}/auth/logout`, null));
    } catch {
      // La sesión local ya se cerró; la cookie vence sola
    }
  }

  /** El servidor dio la sesión por terminada: vuelve al ingreso recordando la página para regresar después. */
  expirar(): void {
    const volver = this.router.url;
    this.limpiar();
    this.difundir({ tipo: 'salida', motivo: 'expirada' });
    void this.router.navigate(['/ingresar'], { queryParams: { motivo: 'expirada', volver: volver === '/' ? null : volver } });
  }

  private async renovarAhora(version: number): Promise<ResultadoRenovacion> {
    // Mientras esperaba el candado, otra pestaña ya renovó y nos pasó su token
    if (this.version !== version && this.autenticado()) return 'ok';
    try {
      const r = await firstValueFrom(this.http.post<SesionResponse>(`${API}/auth/refresh`, null).pipe(timeout(10_000)));
      this.aplicar(r.accessToken, r.usuario);
      return 'ok';
    } catch (e) {
      // Sin conexión no se pierde la sesión: se reintentará con la próxima petición
      if (e instanceof HttpErrorResponse && (e.status === 401 || e.status === 403)) {
        this.limpiar();
        return 'expirada';
      }
      return 'sin-conexion';
    }
  }

  private recibir(m: Mensaje): void {
    if (m.tipo === 'sesion') {
      const estabaFuera = !this.autenticado();
      this.aplicar(m.token, m.usuario, false);
      // Si esta pestaña estaba en el ingreso, entra también (al destino que tenía pendiente)
      const url = this.router.parseUrl(this.router.url);
      if (estabaFuera && url.root.children['primary']?.segments[0]?.path === 'ingresar') {
        void this.router.navigateByUrl(rutaSegura(url.queryParams['volver']));
      }
    } else if (this.autenticado()) {
      this.limpiar();
      void this.router.navigate(['/ingresar'], { queryParams: { motivo: m.motivo } });
    }
  }

  private aplicar(token: string, usuario: UsuarioSesion, difundir = true): void {
    this.estado.set({ token, usuario });
    this.version++;
    this.programarRenovacion(vigenciaMs(token));
    if (difundir) this.difundir({ tipo: 'sesion', token, usuario });
  }

  private difundir(m: Mensaje): void {
    try {
      this.canal?.postMessage(m);
    } catch {
      // Canal cerrado (p. ej. al destruir la aplicación): nada que avisar
    }
  }

  private programarRenovacion(vigencia: number): void {
    clearTimeout(this.temporizador);
    this.temporizador = setTimeout(() => void this.renovar(), Math.max(5_000, vigencia - ANTICIPO_MS));
  }

  private limpiar(): void {
    clearTimeout(this.temporizador);
    this.estado.set(null);
  }
}

/** Ejecuta fn con un candado compartido entre pestañas (Web Locks); sin soporte, la ejecuta directamente. */
function conCandado<T>(nombre: string, fn: () => Promise<T>): Promise<T> {
  const locks = typeof navigator === 'undefined' ? undefined : navigator.locks;
  return locks ? locks.request(nombre, fn) : fn();
}

/**
 * Vigencia del JWT según sus propios claims (exp − iat), sin depender del reloj del equipo,
 * que puede estar desfasado respecto del servidor.
 */
export function vigenciaMs(jwt: string): number {
  try {
    const base64 = jwt.split('.')[1]!.replace(/-/g, '+').replace(/_/g, '/');
    const { exp, iat } = JSON.parse(atob(base64)) as { exp: number; iat: number };
    return (exp - iat) * 1000;
  } catch {
    return 5 * 60_000;
  }
}
