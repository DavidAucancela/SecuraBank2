import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { form, FormField, required } from '@angular/forms/signals';
import { Campo, Control } from './campo';

@Component({
  imports: [Campo, Control, FormField],
  template: `
    <app-campo etiqueta="Nombre" ayuda="Como figura en la cédula" [campo]="f.nombre" [error]="errorServidor()">
      <input appControl [formField]="f.nombre" />
    </app-campo>
  `,
})
class Anfitrion {
  modelo = signal({ nombre: '' });
  f = form(this.modelo, (p) => required(p.nombre, { message: 'Obligatorio' }));
  errorServidor = signal<string | null>(null);
}

describe('Campo', () => {
  async function crear() {
    const fixture = TestBed.createComponent(Anfitrion);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    return { fixture, el, input: el.querySelector('input')!, label: el.querySelector('label')! };
  }

  it('enlaza etiqueta, control y ayuda por id', async () => {
    const { el, input, label } = await crear();
    expect(label.getAttribute('for')).toBe(input.id);
    const ayuda = el.querySelector(`#${input.getAttribute('aria-describedby')}`);
    expect(ayuda?.textContent).toContain('Como figura en la cédula');
    expect(label.textContent).toContain('*'); // obligatorio según el esquema
  });

  it('muestra el error solo después de tocar el campo', async () => {
    const { fixture, el, input } = await crear();
    expect(el.textContent).not.toContain('Obligatorio');
    expect(input.getAttribute('aria-invalid')).toBeNull();
    input.dispatchEvent(new Event('blur'));
    await fixture.whenStable();
    expect(el.textContent).toContain('Obligatorio');
    expect(input.getAttribute('aria-invalid')).toBe('true');
  });

  it('el error del servidor se muestra aunque el campo no se haya tocado', async () => {
    const { fixture, el, input } = await crear();
    fixture.componentInstance.errorServidor.set('La cédula ya está registrada');
    await fixture.whenStable();
    expect(el.textContent).toContain('La cédula ya está registrada');
    expect(input.getAttribute('aria-invalid')).toBe('true');
  });
});
