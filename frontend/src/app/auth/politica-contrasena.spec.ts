import { Politica, evaluarContrasena } from './politica-contrasena';

/** Lo que publica servicio-auth en GET /api/auth/politica-contrasena. */
const POLITICA: Politica = {
  minimo: 12, maximo: 128, minimoDistintos: 5,
  previsibles: ['123456789', 'abcdefgh', 'contrasena', 'contraseña', 'cooperativa', 'password', 'qwertyuiop', 'securabank'],
};

describe('Evaluación de la contraseña con la política del servidor', () => {
  const fallidas = (c: string, u = 'asesor1') => evaluarContrasena(c, u, POLITICA).reglas.filter((r) => !r.cumple).map((r) => r.texto);

  it('vacía: nada se marca como cumplido', () => {
    const e = evaluarContrasena('', 'asesor1', POLITICA);
    expect(e.reglas.every((r) => !r.cumple)).toBe(true);
    expect(e.fuerza).toBe(0);
    expect(e.etiqueta).toBe('');
  });

  it('rechaza las mismas que el servidor y dice qué palabra sobra', () => {
    expect(fallidas('corta')).toContain('Al menos 12 caracteres');
    expect(fallidas('mi-usuario-es-Asesor1')).toContain('No contiene su nombre de usuario');
    expect(fallidas('aaaaaaaaaaaaaaaa')).toContain('Al menos 5 caracteres distintos');
    expect(fallidas('la cooperativa es mia')).toContain('Sin palabras previsibles (contiene «cooperativa»)');
    expect(fallidas('x'.repeat(60) + 'abcdefghijklmnopqrstuvwxyz'.repeat(3))).toContain('Como máximo 128 caracteres');
  });

  it('usa los parámetros recibidos, no valores propios', () => {
    const estricta = { ...POLITICA, minimo: 16, minimoDistintos: 8 };
    expect(evaluarContrasena('tigres y trigo', 'asesor1', estricta).reglas.map((r) => r.texto))
      .toEqual(expect.arrayContaining(['Al menos 16 caracteres', 'Al menos 8 caracteres distintos']));
  });

  it('la longitud manda: una frase larga es excelente sin símbolos raros', () => {
    expect(evaluarContrasena('tres tigres comen trigo 9', 'asesor1', POLITICA)).toMatchObject({ valida: true, fuerza: 4 });
    expect(evaluarContrasena('Tigres-9-trigo', 'asesor1', POLITICA).fuerza).toBe(2);
    expect(evaluarContrasena('tigresytrigo', 'asesor1', POLITICA).etiqueta).toBe('Aceptable');
  });
});
