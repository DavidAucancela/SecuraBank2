import { Component, computed, Directive, inject, input } from '@angular/core';

let siguienteId = 0;

/** Lo que el campo necesita del estado de un campo de Signal Forms (FieldState lo cumple). */
export interface EstadoCampo {
  touched(): boolean;
  invalid(): boolean;
  required(): boolean;
  errors(): readonly { message?: string }[];
}

/**
 * Campo de formulario accesible: etiqueta, control, ayuda y error, enlazados por id.
 * Con Signal Forms, el error se muestra cuando el campo fue tocado y es inválido;
 * `error` permite además mostrar un error del servidor.
 *
 * <app-campo etiqueta="Cédula" ayuda="10 dígitos" [campo]="f.cedula">
 *   <input appControl [formField]="f.cedula" />
 * </app-campo>
 */
@Component({
  selector: 'app-campo',
  template: `
    <label class="etiqueta" [attr.for]="idControl">
      {{ etiqueta() }}
      @if (obligatorio()) { <span class="obligatorio" aria-hidden="true">*</span> }
      @if (opcional()) { <span class="opcional">(opcional)</span> }
    </label>
    <div class="contenedor" [class.con-prefijo]="prefijo()">
      @if (prefijo(); as p) { <span class="prefijo" aria-hidden="true">{{ p }}</span> }
      <ng-content />
      <ng-content select="[sufijo]" />
    </div>
    <div class="mensaje" [id]="idMensaje" aria-live="polite">
      @if (mensajeError(); as m) { <p class="error">{{ m }}</p> }
      @else if (ayuda()) { <p class="ayuda">{{ ayuda() }}</p> }
    </div>
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: 6px; min-width: 0; }
    .etiqueta { font-size: var(--texto-sm); font-weight: var(--peso-medio); color: var(--texto); }
    .obligatorio { color: var(--peligro-texto); margin-left: 2px; }
    .opcional { color: var(--texto-tenue); font-weight: var(--peso-normal); margin-left: 4px; }
    .contenedor { position: relative; display: flex; align-items: center; }
    .prefijo { position: absolute; left: var(--esp-3); color: var(--texto-tenue); font-size: var(--texto-md); pointer-events: none; }
    .con-prefijo ::ng-deep .control { padding-left: calc(var(--esp-3) + 1.1em); }
    ::ng-deep [sufijo] { position: absolute; right: 4px; }
    .mensaje:empty { display: none; }
    .ayuda, .error { font-size: var(--texto-xs); }
    .ayuda { color: var(--texto-tenue); }
    .error { color: var(--peligro-texto); font-weight: var(--peso-medio); }
  `,
})
export class Campo {
  etiqueta = input.required<string>();
  ayuda = input<string>();
  /** Campo de Signal Forms (f.cedula). Basta con su estado: tocado, inválido, errores y si es obligatorio. */
  campo = input<() => EstadoCampo>();
  error = input<string | null | undefined>();
  prefijo = input<string>();
  opcional = input(false);

  readonly idControl = `campo-${++siguienteId}`;
  readonly idMensaje = `${this.idControl}-mensaje`;

  readonly mensajeError = computed(() => {
    const externo = this.error();
    if (externo) return externo;
    const estado = this.campo()?.();
    if (!estado || !estado.touched() || !estado.invalid()) return null;
    return estado.errors()[0]?.message ?? 'Valor inválido';
  });

  readonly obligatorio = computed(() => this.campo()?.().required() ?? false);
  readonly tieneMensaje = computed(() => !!this.mensajeError() || !!this.ayuda());
}

/** Control nativo dentro de un app-campo: toma el id, la descripción y el estado de error del campo. */
@Directive({
  selector: 'input[appControl], select[appControl], textarea[appControl]',
  host: {
    class: 'control',
    '[attr.id]': 'campo?.idControl',
    '[attr.aria-describedby]': 'campo?.tieneMensaje() ? campo.idMensaje : null',
    '[attr.aria-invalid]': 'campo?.mensajeError() ? "true" : null',
  },
})
export class Control {
  protected campo = inject(Campo, { optional: true });
}
