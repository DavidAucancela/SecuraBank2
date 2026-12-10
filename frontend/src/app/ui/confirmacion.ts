import { Dialog, DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { Component, inject, Injectable, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { IconoSvg } from './icono';
import { firstValueFrom } from 'rxjs';
import { Boton } from './boton';
import { Icono } from './iconos';

export interface OpcionesConfirmacion {
  titulo: string;
  mensaje?: string;
  /** Pares etiqueta/valor que resumen lo que se va a hacer (monto, cuenta, socio...). */
  detalles?: [string, string][];
  confirmar?: string;
  cancelar?: string;
  /** Acción destructiva o irreversible: botón rojo y el foco empieza en Cancelar. */
  peligro?: boolean;
  /** Pide un motivo obligatorio antes de confirmar (p. ej. rechazo). */
  motivo?: { etiqueta: string; placeholder?: string; maximo?: number };
}

interface Resultado { motivo: string }
interface DatosDialogo extends OpcionesConfirmacion { idTitulo: string }

let siguienteId = 0;

@Component({
  imports: [Boton, IconoSvg, FormsModule],
  template: `
    <div class="dialogo" [class.peligro]="o.peligro">
      <div class="cabecera">
        <span class="icono"><svg [appIcono]="o.peligro ? icono.aviso : icono.info" size="20"></svg></span>
        <div class="textos">
          <h2 [id]="o.idTitulo">{{ o.titulo }}</h2>
          @if (o.mensaje) { <p class="mensaje">{{ o.mensaje }}</p> }
        </div>
      </div>
      @if (o.detalles?.length) {
        <dl class="detalles">
          @for (d of o.detalles; track d[0]) { <div><dt>{{ d[0] }}</dt><dd>{{ d[1] }}</dd></div> }
        </dl>
      }
      @if (o.motivo; as m) {
        <label class="motivo">
          <span>{{ m.etiqueta }}</span>
          <textarea class="control" rows="3" [maxlength]="m.maximo ?? 255" [placeholder]="m.placeholder ?? ''"
                    [ngModel]="motivo()" (ngModelChange)="motivo.set($event)" data-autofocus></textarea>
        </label>
      }
      <div class="pie">
        <button appBoton variante="secundario" type="button" (click)="ref.close()" [attr.data-autofocus]="o.peligro && !o.motivo ? '' : null">
          {{ o.cancelar ?? 'Cancelar' }}
        </button>
        <button appBoton [variante]="o.peligro ? 'peligro' : 'primario'" type="button" [disabled]="o.motivo && !motivo().trim()"
                (click)="ref.close({ motivo: motivo().trim() })" [attr.data-autofocus]="!o.peligro && !o.motivo ? '' : null">
          {{ o.confirmar ?? 'Confirmar' }}
        </button>
      </div>
    </div>
  `,
  styles: `
    .dialogo { width: min(30rem, calc(100vw - 2rem)); background: var(--superficie-elevada); border: 1px solid var(--borde);
      border-radius: var(--radio-xl); box-shadow: var(--sombra-3); padding: var(--esp-6); display: flex; flex-direction: column;
      gap: var(--esp-5); animation: aparecer var(--duracion) var(--curva); }
    .cabecera { display: flex; gap: var(--esp-4); }
    .icono { flex-shrink: 0; display: grid; place-items: center; width: 2.5rem; height: 2.5rem; border-radius: 50%;
      background: var(--accion-suave); color: var(--accion-suave-texto); }
    .peligro .icono { background: var(--peligro-suave); color: var(--peligro-texto); }
    h2 { font-size: var(--texto-lg); }
    .mensaje { margin-top: var(--esp-1); color: var(--texto-suave); font-size: var(--texto-md); }
    .detalles { display: grid; gap: var(--esp-2); padding: var(--esp-4); border-radius: var(--radio); background: var(--superficie-sutil); }
    .detalles div { display: flex; justify-content: space-between; gap: var(--esp-4); font-size: var(--texto-md); }
    .detalles dt { color: var(--texto-suave); }
    .detalles dd { font-weight: var(--peso-semi); text-align: right; font-variant-numeric: tabular-nums; }
    .motivo { display: flex; flex-direction: column; gap: 6px; font-size: var(--texto-sm); font-weight: var(--peso-medio); }
    .pie { display: flex; justify-content: flex-end; gap: var(--esp-2); }
    @keyframes aparecer { from { opacity: 0; transform: translateY(6px) scale(0.98); } }
  `,
})
export class DialogoConfirmacion {
  protected ref = inject<DialogRef<Resultado>>(DialogRef);
  protected o = inject<DatosDialogo>(DIALOG_DATA);
  protected icono = Icono;
  protected motivo = signal('');
}

/** Confirmación modal antes de acciones con consecuencias (dinero, estados, datos de otros). */
@Injectable({ providedIn: 'root' })
export class Confirmacion {
  private dialog = inject(Dialog);

  /** Resuelve true si el usuario confirma. */
  async confirmar(opciones: OpcionesConfirmacion): Promise<boolean> {
    return (await this.abrir(opciones)) !== undefined;
  }

  /** Resuelve el motivo escrito, o null si cancela. */
  async pedirMotivo(opciones: OpcionesConfirmacion & { motivo: NonNullable<OpcionesConfirmacion['motivo']> }): Promise<string | null> {
    return (await this.abrir(opciones))?.motivo ?? null;
  }

  private abrir(opciones: OpcionesConfirmacion): Promise<Resultado | undefined> {
    const idTitulo = `dialogo-titulo-${++siguienteId}`;
    const ref = this.dialog.open<Resultado, DatosDialogo, DialogoConfirmacion>(DialogoConfirmacion, {
      data: { ...opciones, idTitulo },
      role: opciones.peligro ? 'alertdialog' : 'dialog',
      ariaLabelledBy: idTitulo,
      backdropClass: 'velo',
      panelClass: 'dialogo-panel',
      autoFocus: '[data-autofocus]',
      restoreFocus: true,
    });
    return firstValueFrom(ref.closed);
  }
}
