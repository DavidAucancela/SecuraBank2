import { resumirAgente } from './accesos';

describe('Bitácora: resumen del navegador', () => {
  it('resume el User-Agent en navegador y sistema', () => {
    expect(resumirAgente('Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/157.0.0.0 Safari/537.36'))
      .toBe('Chrome 157 · macOS');
    expect(resumirAgente('Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Safari/537.36 Edg/140.0'))
      .toBe('Edge 140 · Windows');
    expect(resumirAgente('Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1'))
      .toBe('Safari 18 · iOS');
    expect(resumirAgente('curl/8.7.1')).toBe('curl 8.7.1');
  });

  it('deja intactos los demás detalles', () => {
    expect(resumirAgente('Contraseña incorrecta (intento 2)')).toBe('Contraseña incorrecta (intento 2)');
    expect(resumirAgente('Roles: ADMIN')).toBe('Roles: ADMIN');
  });
});
