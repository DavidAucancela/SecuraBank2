import { evaluarContrasena } from './politica-contrasena';

describe('Política de contraseña (espejo de PoliticaContrasena.java)', () => {
  const reglaFallida = (c: string, u = 'asesor1') => evaluarContrasena(c, u).reglas.filter((r) => !r.cumple).map((r) => r.texto);

  it('vacía: nada se marca como cumplido', () => {
    const e = evaluarContrasena('', 'asesor1');
    expect(e.reglas.every((r) => !r.cumple)).toBe(true);
    expect(e.fuerza).toBe(0);
    expect(e.etiqueta).toBe('');
  });

  it('rechaza las mismas que el servidor', () => {
    expect(reglaFallida('corta')).toContain('Al menos 12 caracteres');
    expect(reglaFallida('mi-usuario-es-Asesor1')).toContain('No contiene su nombre de usuario');
    expect(reglaFallida('aaaaaaaaaaaaaaaa')).toContain('Al menos 5 caracteres distintos');
    expect(reglaFallida('la cooperativa es mia')).toContain('Sin palabras previsibles (contraseña, cooperativa…)');
  });

  it('la longitud manda: una frase larga es excelente sin símbolos raros', () => {
    const e = evaluarContrasena('tres tigres comen trigo 9', 'asesor1');
    expect(e.valida).toBe(true);
    expect(e.fuerza).toBe(4);
    expect(evaluarContrasena('Tigres-9-trigo', 'asesor1').fuerza).toBe(2);
    expect(evaluarContrasena('tigresytrigo', 'asesor1').etiqueta).toBe('Aceptable');
  });
});
