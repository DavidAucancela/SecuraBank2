import { TestBed } from '@angular/core/testing';
import { Confirmacion } from './confirmacion';

/** El diálogo se monta en el overlay del CDK, fuera del componente: se busca en document. */
async function esperarDialogo() {
  await new Promise((r) => setTimeout(r));
  TestBed.tick();
  return document.querySelector<HTMLElement>('[role="dialog"], [role="alertdialog"]')!;
}

function botones(d: HTMLElement) {
  const [cancelar, confirmar] = Array.from(d.querySelectorAll<HTMLButtonElement>('.pie button'));
  return { cancelar, confirmar };
}

describe('Confirmacion', () => {
  afterEach(() => document.querySelectorAll('.cdk-overlay-container').forEach((n) => (n.innerHTML = '')));

  it('resuelve true al confirmar y muestra el resumen', async () => {
    const promesa = TestBed.inject(Confirmacion).confirmar({ titulo: 'Confirmar retiro', detalles: [['Monto', '$120,00']], confirmar: 'Retirar' });
    const d = await esperarDialogo();
    expect(d.getAttribute('role')).toBe('dialog');
    expect(document.getElementById(d.getAttribute('aria-labelledby')!)?.textContent).toBe('Confirmar retiro');
    expect(d.textContent).toContain('$120,00');
    botones(d).confirmar.click();
    await expect(promesa).resolves.toBe(true);
  });

  it('resuelve false al cancelar; una acción peligrosa es alertdialog', async () => {
    const promesa = TestBed.inject(Confirmacion).confirmar({ titulo: 'Inactivar socio', peligro: true });
    const d = await esperarDialogo();
    expect(d.getAttribute('role')).toBe('alertdialog');
    botones(d).cancelar.click();
    await expect(promesa).resolves.toBe(false);
  });

  it('exige el motivo antes de confirmar y lo devuelve sin espacios', async () => {
    const promesa = TestBed.inject(Confirmacion).pedirMotivo({ titulo: 'Rechazar', motivo: { etiqueta: 'Motivo' }, peligro: true });
    const d = await esperarDialogo();
    const { confirmar } = botones(d);
    expect(confirmar.disabled).toBe(true);
    const texto = d.querySelector('textarea')!;
    texto.value = '  Sin capacidad de pago  ';
    texto.dispatchEvent(new Event('input'));
    await new Promise((r) => setTimeout(r));
    TestBed.tick();
    expect(confirmar.disabled).toBe(false);
    confirmar.click();
    await expect(promesa).resolves.toBe('Sin capacidad de pago');
  });
});
