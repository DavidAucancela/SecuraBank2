import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, computed, inject, input, signal } from '@angular/core';
import { FormField, form, required, submit } from '@angular/forms/signals';
import { Router } from '@angular/router';
import { Alerta, Boton, Campo, Control, IconoSvg, Icono } from '../ui';
import { DetectorMayusculas, VerContrasena } from './campo-contrasena';
import { rutaSegura } from './guardas';
import { MotivoSalida, Sesion } from './sesion';

type Problema =
  | { tipo: 'credenciales' }
  | { tipo: 'bloqueada'; minutos: number }
  | { tipo: 'demasiados'; hasta: number }
  | { tipo: 'sin-conexion' }
  | { tipo: 'otro'; mensaje: string };

const AVISOS: Record<MotivoSalida, { tono: 'info' | 'aviso' | 'exito'; texto: string }> = {
  expirada: { tono: 'info', texto: 'Su sesión expiró. Ingrese de nuevo para continuar donde estaba.' },
  inactividad: { tono: 'aviso', texto: 'Cerramos su sesión tras 15 minutos sin actividad.' },
  salida: { tono: 'exito', texto: 'Sesión cerrada. Hasta pronto.' },
  bloqueada: { tono: 'aviso', texto: 'Por intentos fallidos con la contraseña, su cuenta quedó bloqueada 15 minutos y se cerraron sus sesiones. Si no fue usted, avise a un administrador.' },
};

@Component({
  selector: 'app-ingreso',
  imports: [FormField, Campo, Control, Boton, Alerta, IconoSvg, VerContrasena],
  template: `
    <div class="pantalla">
      <section class="marca" aria-hidden="true">
        <div class="logo"><svg [appIcono]="icono.cooperativa" size="26"></svg></div>
        <div class="titulares">
          <p class="nombre">SecuraBank</p>
          <p class="lema">Core de ahorro y crédito para la cooperativa</p>
        </div>
        <ul class="puntos">
          <li><svg [appIcono]="icono.socios" size="18"></svg>Socios, cuentas y créditos en un solo lugar</li>
          <li><svg [appIcono]="icono.auditoria" size="18"></svg>Cada operación queda registrada con su autor</li>
          <li><svg [appIcono]="icono.seguridad" size="18"></svg>La sesión se cierra sola tras 15 minutos sin uso</li>
        </ul>
        <p class="pie">Uso exclusivo del personal autorizado</p>
      </section>

      <main class="lado-form">
        <form class="tarjeta-ingreso" (submit)="ingresar($event)" novalidate aria-labelledby="titulo-ingreso">
          <div class="logo-movil" aria-hidden="true"><svg [appIcono]="icono.cooperativa" size="22"></svg> SecuraBank</div>
          <h1 id="titulo-ingreso">Ingresar</h1>
          <p class="sub">Use su usuario de la cooperativa.</p>

          @if (aviso(); as a) { <app-alerta [tono]="a.tono">{{ a.texto }}</app-alerta> }

          @switch (problema()?.tipo) {
            @case ('credenciales') {
              <app-alerta tono="peligro" titulo="Usuario o contraseña incorrectos">
                Tras 5 intentos fallidos la cuenta se bloquea 15 minutos.
              </app-alerta>
            }
            @case ('bloqueada') {
              <app-alerta tono="aviso" titulo="Cuenta bloqueada temporalmente">
                Demasiados intentos fallidos. Intente de nuevo en {{ minutosBloqueo() }}
                {{ minutosBloqueo() === 1 ? 'minuto' : 'minutos' }} o pida el desbloqueo a un administrador.
              </app-alerta>
            }
            @case ('demasiados') {
              <app-alerta tono="aviso" titulo="Demasiados intentos desde esta red">
                Espere {{ esperaSegundos() }} s antes de volver a intentar.
              </app-alerta>
            }
            @case ('sin-conexion') {
              <app-alerta tono="peligro" titulo="Sin conexión con el servidor">
                Revise su conexión o intente en unos segundos.
              </app-alerta>
            }
            @case ('otro') { <app-alerta tono="peligro">{{ mensajeOtro() }}</app-alerta> }
          }

          <app-campo etiqueta="Usuario" [campo]="f.usuario">
            <input appControl [formField]="f.usuario" autocomplete="username" autocapitalize="none"
                   spellcheck="false" data-autofocus />
          </app-campo>

          <app-campo #campoClave etiqueta="Contraseña" [campo]="f.contrasena">
            <input appControl class="con-sufijo" [type]="visible() ? 'text' : 'password'" [formField]="f.contrasena"
                   autocomplete="current-password" (keydown)="mayus.detectar($event)" (keyup)="mayus.detectar($event)" />
            <app-ver-contrasena sufijo [(visible)]="visible" [control]="campoClave.idControl" />
          </app-campo>
          <p class="mayus" role="status">
            @if (mayus.activas()) { <svg [appIcono]="icono.mayusculas" size="14"></svg>Bloq Mayús está activado }
          </p>

          <button appBoton type="submit" tamano="lg" bloque [cargando]="enviando()" [disabled]="esperaSegundos() > 0">
            <svg [appIcono]="icono.ingresar" size="18"></svg>Ingresar
          </button>
          <p class="ayuda">¿Olvidó su contraseña? Pida a un administrador que la restablezca.</p>

          @if (invitadoDisponible()) {
            <div class="separador" role="separator"><span>o</span></div>
            <button appBoton type="button" variante="secundario" tamano="lg" bloque [cargando]="entrandoInvitado()"
                    [disabled]="enviando() || esperaSegundos() > 0" (click)="ingresarInvitado()">
              <svg [appIcono]="icono.soloLectura" size="18"></svg>Entrar como invitado
            </button>
            <p class="ayuda">Solo lectura, con datos de prueba. No necesita usuario ni contraseña.</p>
          }
        </form>
      </main>
    </div>
  `,
  styles: `
    :host { display: block; min-height: 100dvh; background: var(--fondo); }
    .pantalla { display: grid; grid-template-columns: minmax(22rem, 5fr) 7fr; min-height: 100dvh; }
    .marca { position: relative; overflow: hidden; display: flex; flex-direction: column; gap: var(--esp-8);
      padding: var(--esp-12) var(--esp-10); color: #fff;
      background: radial-gradient(120% 80% at 0% 0%, var(--petroleo-500) 0%, transparent 60%),
                  linear-gradient(160deg, var(--petroleo-700), var(--petroleo-950)); }
    .marca::after { content: ''; position: absolute; inset: auto -20% -30% auto; width: 28rem; height: 28rem; border-radius: 50%;
      border: 1px solid rgb(255 255 255 / 0.08); box-shadow: 0 0 0 4rem rgb(255 255 255 / 0.03); }
    .logo { display: grid; place-items: center; width: 3rem; height: 3rem; border-radius: var(--radio-lg);
      background: rgb(255 255 255 / 0.12); }
    .nombre { font-size: var(--texto-3xl); font-weight: var(--peso-semi); letter-spacing: -0.02em; }
    .lema { margin-top: var(--esp-2); color: rgb(255 255 255 / 0.78); font-size: var(--texto-lg); max-width: 22rem; }
    .puntos { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: var(--esp-4); }
    .puntos li { display: flex; gap: var(--esp-3); align-items: center; color: rgb(255 255 255 / 0.88); }
    .puntos svg { flex-shrink: 0; padding: 6px; box-sizing: content-box; border-radius: var(--radio); background: rgb(255 255 255 / 0.1); }
    .pie { margin-top: auto; font-size: var(--texto-sm); color: rgb(255 255 255 / 0.6); }
    .lado-form { display: grid; place-items: center; padding: var(--esp-8) var(--esp-4); }
    .tarjeta-ingreso { width: min(25rem, 100%); display: flex; flex-direction: column; gap: var(--esp-4); }
    h1 { font-size: var(--texto-2xl); }
    .sub { margin-top: calc(-1 * var(--esp-3)); color: var(--texto-suave); }
    .con-sufijo { padding-right: 2.75rem; }
    .mayus:empty { display: none; }
    .mayus { display: flex; align-items: center; gap: var(--esp-1); margin-top: calc(-1 * var(--esp-2));
      font-size: var(--texto-xs); color: var(--aviso-texto); font-weight: var(--peso-medio); }
    .separador { display: flex; align-items: center; gap: var(--esp-3); color: var(--texto-tenue); font-size: var(--texto-sm); }
    .separador::before, .separador::after { content: ''; flex: 1; height: 1px; background: var(--borde); }
    .ayuda { font-size: var(--texto-sm); color: var(--texto-tenue); text-align: center; }
    .logo-movil { display: none; align-items: center; gap: var(--esp-2); font-weight: var(--peso-semi); color: var(--accion); }
    @media (max-width: 900px) {
      .pantalla { grid-template-columns: 1fr; }
      .marca { display: none; }
      .logo-movil { display: flex; }
    }
  `,
})
export class Ingreso {
  private sesion = inject(Sesion);
  private router = inject(Router);
  protected icono = Icono;

  /** ?motivo= y ?volver= de la URL (withComponentInputBinding). */
  motivo = input<string>();
  volver = input<string>();

  protected modelo = signal({ usuario: '', contrasena: '' });
  protected f = form(this.modelo, (p) => {
    required(p.usuario, { message: 'Ingrese su usuario' });
    required(p.contrasena, { message: 'Ingrese su contraseña' });
  });
  protected visible = signal(false);
  protected mayus = new DetectorMayusculas();
  protected enviando = signal(false);
  protected entrandoInvitado = signal(false);
  /** El botón de invitado solo aparece si el servidor lo habilitó (demostraciones con datos de prueba). */
  protected invitadoDisponible = signal(false);
  protected problema = signal<Problema | null>(null);
  private ahora = signal(Date.now());

  protected aviso = computed(() => (this.problema() ? null : AVISOS[this.motivo() as MotivoSalida] ?? null));
  protected minutosBloqueo = computed(() => { const p = this.problema(); return p?.tipo === 'bloqueada' ? p.minutos : 0; });
  protected mensajeOtro = computed(() => { const p = this.problema(); return p?.tipo === 'otro' ? p.mensaje : ''; });
  protected esperaSegundos = computed(() => {
    const p = this.problema();
    return p?.tipo === 'demasiados' ? Math.max(0, Math.ceil((p.hasta - this.ahora()) / 1000)) : 0;
  });

  constructor() {
    const t = setInterval(() => { if (this.problema()?.tipo === 'demasiados') this.ahora.set(Date.now()); }, 1000);
    inject(DestroyRef).onDestroy(() => clearInterval(t));
    void this.sesion.invitadoDisponible().then((v) => this.invitadoDisponible.set(v));
  }

  async ingresarInvitado(): Promise<void> {
    this.entrandoInvitado.set(true);
    this.problema.set(null);
    try {
      await this.sesion.ingresarInvitado();
      await this.router.navigateByUrl(rutaSegura(this.volver()));
    } catch (err) {
      this.problema.set(clasificar(err));
      this.ahora.set(Date.now());
    } finally {
      this.entrandoInvitado.set(false);
    }
  }

  async ingresar(e: Event): Promise<void> {
    e.preventDefault();
    await submit(this.f, async () => {
      this.enviando.set(true);
      this.problema.set(null);
      try {
        const { usuario, contrasena } = this.modelo();
        const u = await this.sesion.ingresar(usuario.trim(), contrasena);
        const destino = rutaSegura(this.volver());
        if (u.debeCambiarContrasena) {
          await this.router.navigate(['/cambiar-contrasena'], { queryParams: { volver: destino === '/' ? null : destino } });
        } else {
          await this.router.navigateByUrl(destino);
        }
      } catch (err) {
        this.problema.set(clasificar(err));
        this.ahora.set(Date.now());
        // No se conserva la contraseña tras un fallo; el campo vuelve a estar sin tocar para no marcarlo en rojo
        this.f.contrasena().reset('');
      } finally {
        this.enviando.set(false);
      }
      return undefined;
    });
  }
}

function clasificar(e: unknown): Problema {
  if (!(e instanceof HttpErrorResponse)) return { tipo: 'otro', mensaje: 'Ocurrió un error inesperado' };
  switch (e.status) {
    case 401: return { tipo: 'credenciales' };
    case 423: return { tipo: 'bloqueada', minutos: Number(e.error?.minutos) || 15 };
    case 429: return { tipo: 'demasiados', hasta: Date.now() + (Number(e.headers.get('Retry-After')) || 60) * 1000 };
    case 0: case 502: case 503: case 504: return { tipo: 'sin-conexion' };
    default: return { tipo: 'otro', mensaje: e.error?.detail ?? 'No se pudo ingresar' };
  }
}
