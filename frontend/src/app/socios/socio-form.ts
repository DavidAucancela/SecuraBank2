import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { email, form, FormField, maxLength, min, pattern, readonly, required, submit, validate } from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';
import { IconoSvg } from '../ui/icono';
import { firstValueFrom } from 'rxjs';
import { SociosApi } from '../core/api';
import { ErrorApi, leerError } from '../core/errores';
import { Avisos, Boton, Campo, Control, Encabezado, ErrorComponent, Icono } from '../ui';
import { cedulaValida } from './cedula';

interface ModeloSocio {
  cedula: string;
  nombres: string;
  apellidos: string;
  email: string;
  telefono: string;
  ingresosMensuales: number | null;
}

const VACIO: ModeloSocio = { cedula: '', nombres: '', apellidos: '', email: '', telefono: '', ingresosMensuales: null };

@Component({
  imports: [FormField, RouterLink, IconoSvg, Boton, Campo, Control, Encabezado, ErrorComponent],
  template: `
    <app-encabezado [titulo]="id() ? 'Editar socio' : 'Nuevo socio'"
                    [subtitulo]="id() ? 'La cédula y la fecha de ingreso no se modifican.' : 'Registra a una persona como socia de la cooperativa.'"
                    [volver]="id() ? ['/socios', id()] : ['/socios']" [textoVolver]="id() ? 'Volver al socio' : 'Volver a socios'" />

    <form class="tarjeta" novalidate (submit)="guardar($event)">
      <div class="tarjeta-cuerpo pila" style="--gap: var(--esp-6)">
        <app-error [error]="error()" [sinCampos]="true" />

        <fieldset>
          <legend>Identificación</legend>
          <div class="rejilla">
            <app-campo etiqueta="Cédula" ayuda="10 dígitos, se valida con el dígito verificador" [campo]="f.cedula" [error]="errorServidor()['cedula']">
              <input appControl [formField]="f.cedula" inputmode="numeric" autocomplete="off" />
            </app-campo>
            <app-campo etiqueta="Nombres" [campo]="f.nombres" [error]="errorServidor()['nombres']">
              <input appControl [formField]="f.nombres" autocomplete="given-name" />
            </app-campo>
            <app-campo etiqueta="Apellidos" [campo]="f.apellidos" [error]="errorServidor()['apellidos']">
              <input appControl [formField]="f.apellidos" autocomplete="family-name" />
            </app-campo>
          </div>
        </fieldset>

        <fieldset>
          <legend>Contacto</legend>
          <div class="rejilla">
            <app-campo etiqueta="Email" [opcional]="true" [campo]="f.email" [error]="errorServidor()['email']">
              <input appControl type="email" [formField]="f.email" autocomplete="email" />
            </app-campo>
            <app-campo etiqueta="Teléfono" [opcional]="true" ayuda="Ej. 0991234567" [campo]="f.telefono" [error]="errorServidor()['telefono']">
              <input appControl type="tel" [formField]="f.telefono" inputmode="tel" autocomplete="tel" />
            </app-campo>
          </div>
        </fieldset>

        <fieldset>
          <legend>Información financiera</legend>
          <div class="rejilla">
            <app-campo etiqueta="Ingresos mensuales" prefijo="$" ayuda="Se usa para evaluar la capacidad de pago en los créditos"
                       [campo]="f.ingresosMensuales" [error]="errorServidor()['ingresosMensuales']">
              <input appControl class="num" type="number" step="0.01" [formField]="f.ingresosMensuales" />
            </app-campo>
          </div>
        </fieldset>
      </div>
      <div class="tarjeta-pie fila" style="justify-content: flex-end">
        <a appBoton variante="fantasma" [routerLink]="id() ? ['/socios', id()] : ['/socios']">Cancelar</a>
        <button appBoton type="submit" [cargando]="f().submitting()">
          <svg [appIcono]="icono.confirmar" size="18"></svg>{{ id() ? 'Guardar cambios' : 'Registrar socio' }}
        </button>
      </div>
    </form>
  `,
  styles: `
    fieldset { border: 0; margin: 0; padding: 0; display: flex; flex-direction: column; gap: var(--esp-4); }
    legend { padding: 0; margin-bottom: var(--esp-4); font-size: var(--texto-sm); font-weight: var(--peso-semi);
      color: var(--texto-suave); text-transform: uppercase; letter-spacing: 0.05em; }
    .rejilla { --min: 15rem; }
  `,
})
export class SocioForm implements OnInit {
  /** Viene de la ruta /socios/:id/editar (withComponentInputBinding). */
  id = input<string>();
  private api = inject(SociosApi);
  private router = inject(Router);
  private avisos = inject(Avisos);
  protected icono = Icono;
  protected error = signal<ErrorApi | null>(null);
  protected errorServidor = computed(() => this.error()?.campos ?? {});

  private modelo = signal<ModeloSocio>({ ...VACIO });
  protected f = form(this.modelo, (p) => {
    required(p.cedula, { message: 'La cédula es obligatoria' });
    validate(p.cedula, ({ value }) =>
      value() && !cedulaValida(value()) ? { kind: 'cedula', message: 'Cédula ecuatoriana inválida' } : null);
    maxLength(p.cedula, 10, { message: 'Máximo 10 dígitos' });
    readonly(p.cedula, () => !!this.id());
    required(p.nombres, { message: 'Los nombres son obligatorios' });
    maxLength(p.nombres, 100, { message: 'Máximo 100 caracteres' });
    required(p.apellidos, { message: 'Los apellidos son obligatorios' });
    maxLength(p.apellidos, 100, { message: 'Máximo 100 caracteres' });
    email(p.email, { message: 'Email inválido' });
    maxLength(p.email, 150, { message: 'Máximo 150 caracteres' });
    maxLength(p.telefono, 10, { message: 'Máximo 10 dígitos' });
    pattern(p.telefono, /^0\d{8,9}$/, { message: 'Debe empezar con 0 y tener 9 o 10 dígitos' });
    required(p.ingresosMensuales, { message: 'Indique los ingresos (0 si no tiene)' });
    min(p.ingresosMensuales, 0, { message: 'No puede ser negativo' });
  });

  ngOnInit() {
    const id = this.id();
    if (!id) return;
    this.api.obtener(+id).subscribe({
      next: (s) => this.modelo.set({ ...s, email: s.email ?? '', telefono: s.telefono ?? '', ingresosMensuales: Number(s.ingresosMensuales) }),
      error: (e) => this.error.set(leerError(e)),
    });
  }

  async guardar(evento: Event) {
    evento.preventDefault();
    this.error.set(null);
    await submit(this.f, async () => {
      const v = this.modelo();
      // ingresosMensuales es obligatorio en el esquema: submit no llega aquí si está vacío
      const datos = { ...v, email: v.email || null, telefono: v.telefono || null, ingresosMensuales: v.ingresosMensuales ?? 0 };
      const id = this.id();
      try {
        const s = await firstValueFrom(id ? this.api.actualizar(+id, datos) : this.api.crear(datos));
        this.avisos.exito(id ? 'Cambios guardados' : 'Socio registrado', `${s.apellidos} ${s.nombres}`);
        await this.router.navigate(['/socios', s.id]);
      } catch (e) {
        this.error.set(leerError(e));
      }
      return undefined;
    });
  }
}
