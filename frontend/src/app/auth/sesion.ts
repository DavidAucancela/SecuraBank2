import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom, timeout } from 'rxjs';
import { API } from '../core/api';
import { Rol, SesionResponse, UsuarioSesion } from './modelos';

export type ResultadoRenovacion = 'ok' | 'expirada' | 'sin-conexion';
export type MotivoSalida = 'expirada' | 'inactividad' | 'salida';

interface Estado {
  token: string;
  usuario: UsuarioSesion;
}

/** Con este margen se renueva antes de que venza el token de acceso. */
const ANTICIPO_MS = 60_000;

/**
 * Sesión del usuario. El token de acceso vive solo en memoria (nunca en localStorage: un script inyectado no
 * podría robarlo de ahí). La sesión sobrevive a recargar la página gracias a la cookie httpOnly de renovación.
 */
@Injectable({ providedIn: 'root' })
export class Sesion {
  private http = inject(HttpClient);
  private router = inject(Router);

  private estado = signal<Estado | null>(null);
  private renovacion: Promise<ResultadoRenovacion> | null = null;
  private temporizador?: ReturnType<typeof setTimeout>;

  readonly usuario = computed(() => this.estado()?.usuario ?? null);
  readonly autenticado = computed(() => this.estado() !== null);
  readonly debeCambiarContrasena = computed(() => this.usuario()?.debeCambiarContrasena ?? false);
  readonly esAdmin = computed(() => this.usuario()?.roles.includes('ADMIN') ?? false);

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.temporizador));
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
    this.aplicar(r);
    return r.usuario;
  }

  /**
   * Nuevo token de acceso con la cookie de renovación. Si varias peticiones lo piden a la vez (p. ej. varios 401
   * simultáneos) comparten la misma llamada: con rotación, dos renovaciones paralelas parecerían un robo.
   */
  renovar(): Promise<ResultadoRenovacion> {
    this.renovacion ??= firstValueFrom(this.http.post<SesionResponse>(`${API}/auth/refresh`, null).pipe(timeout(10_000)))
      .then((r): ResultadoRenovacion => {
        this.aplicar(r);
        return 'ok';
      })
      .catch((e: unknown): ResultadoRenovacion => {
        // Sin conexión no se pierde la sesión: se reintentará con la próxima petición
        if (e instanceof HttpErrorResponse && (e.status === 401 || e.status === 403)) {
          this.limpiar();
          return 'expirada';
        }
        return 'sin-conexion';
      })
      .finally(() => (this.renovacion = null));
    return this.renovacion;
  }

  /** Cambia la contraseña; el servidor cierra las demás sesiones y devuelve una nueva con todos los roles. */
  async cambiarContrasena(actual: string, nueva: string): Promise<void> {
    const r = await firstValueFrom(this.http.put<SesionResponse>(`${API}/auth/contrasena`, { actual, nueva }));
    this.aplicar(r);
  }

  async salir(motivo: MotivoSalida = 'salida'): Promise<void> {
    this.limpiar();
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
    void this.router.navigate(['/ingresar'], { queryParams: { motivo: 'expirada', volver: volver === '/' ? null : volver } });
  }

  private aplicar(r: SesionResponse): void {
    this.estado.set({ token: r.accessToken, usuario: r.usuario });
    this.programarRenovacion(vigenciaMs(r.accessToken));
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
