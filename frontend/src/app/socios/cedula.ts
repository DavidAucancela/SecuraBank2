import { AbstractControl, ValidationErrors } from '@angular/forms';

/** Misma regla que el backend: 10 dígitos, provincia 01-24 (o 30), tercer dígito < 6, módulo 10. */
export function cedulaValida(c: string): boolean {
  if (!/^\d{10}$/.test(c)) return false;
  const provincia = +c.substring(0, 2);
  if (!((provincia >= 1 && provincia <= 24) || provincia === 30)) return false;
  if (+c[2] >= 6) return false;
  let suma = 0;
  for (let i = 0; i < 9; i++) {
    let d = +c[i] * (i % 2 === 0 ? 2 : 1);
    if (d > 9) d -= 9;
    suma += d;
  }
  return (10 - (suma % 10)) % 10 === +c[9];
}

export function cedulaValidator(ctrl: AbstractControl): ValidationErrors | null {
  const v = ctrl.value as string;
  return !v || cedulaValida(v) ? null : { cedula: true };
}
