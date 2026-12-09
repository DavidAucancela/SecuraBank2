import { Component, inject, input, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { SociosApi } from '../core/api';
import { ErrorApi, leerError } from '../core/errores';
import { ErrorComponent } from '../core/ui';
import { cedulaValidator } from './cedula';

@Component({
  imports: [ReactiveFormsModule, RouterLink, ErrorComponent],
  template: `
    <h1>{{ id() ? 'Editar socio' : 'Nuevo socio' }}</h1>
    <app-error [error]="error()" />
    <form class="formulario" [formGroup]="form" (ngSubmit)="guardar()">
      <label>Cédula
        <input formControlName="cedula" maxlength="10" [attr.readonly]="id() ? true : null" />
        @if (invalido('cedula')) { <small>Cédula ecuatoriana inválida</small> }
        @if (error()?.campos?.['cedula']; as m) { <small>{{ m }}</small> }
      </label>
      <label>Nombres <input formControlName="nombres" />
        @if (invalido('nombres')) { <small>Obligatorio</small> }</label>
      <label>Apellidos <input formControlName="apellidos" />
        @if (invalido('apellidos')) { <small>Obligatorio</small> }</label>
      <label>Email <input formControlName="email" type="email" />
        @if (invalido('email')) { <small>Email inválido</small> }</label>
      <label>Teléfono <input formControlName="telefono" placeholder="0991234567" />
        @if (invalido('telefono')) { <small>Debe empezar con 0 y tener 9 o 10 dígitos</small> }</label>
      <label>Ingresos mensuales <input formControlName="ingresosMensuales" type="number" min="0" step="0.01" />
        @if (invalido('ingresosMensuales')) { <small>Debe ser un valor mayor o igual a 0</small> }</label>
      <div class="acciones">
        <button type="submit" [disabled]="enviando()">Guardar</button>
        <a [routerLink]="id() ? ['/socios', id()] : ['/socios']">Cancelar</a>
      </div>
    </form>
  `,
})
export class SocioForm implements OnInit {
  /** Viene de la ruta /socios/:id/editar (withComponentInputBinding). */
  id = input<string>();
  private api = inject(SociosApi);
  private router = inject(Router);
  error = signal<ErrorApi | null>(null);
  enviando = signal(false);

  form = inject(FormBuilder).nonNullable.group({
    cedula: ['', [Validators.required, cedulaValidator]],
    nombres: ['', [Validators.required, Validators.maxLength(100)]],
    apellidos: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.email, Validators.maxLength(150)]],
    telefono: ['', Validators.pattern(/^0\d{8,9}$/)],
    ingresosMensuales: [0, [Validators.required, Validators.min(0)]],
  });

  ngOnInit() {
    const id = this.id();
    if (id) {
      this.api.obtener(+id).subscribe({
        next: (s) => this.form.patchValue({ ...s, email: s.email ?? '', telefono: s.telefono ?? '' }),
        error: (e) => this.error.set(leerError(e)),
      });
    }
  }

  invalido(campo: keyof typeof this.form.controls) {
    const c = this.form.controls[campo];
    return c.invalid && (c.touched || c.dirty);
  }

  guardar() {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const v = this.form.getRawValue();
    const datos = { ...v, email: v.email || null, telefono: v.telefono || null };
    const id = this.id();
    const op = id ? this.api.actualizar(+id, datos) : this.api.crear(datos);
    this.enviando.set(true);
    op.subscribe({
      next: (s) => this.router.navigate(['/socios', s.id]),
      error: (e) => { this.error.set(leerError(e)); this.enviando.set(false); },
    });
  }
}
