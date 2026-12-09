import { cedulaValida } from './cedula';

// Mismos casos que CedulaEcuatorianaValidatorTest en el backend
describe('cedulaValida', () => {
  it.each(['1710034065', '0926687856', '1712345675', '0102030400'])('acepta %s', (c) => {
    expect(cedulaValida(c)).toBe(true);
  });
  it.each([
    ['123', 'formato'],
    ['1710034066', 'verificador incorrecto'],
    ['2510034065', 'provincia 25 no existe'],
    ['1770034065', 'tercer dígito >= 6'],
  ])('rechaza %s (%s)', (c) => {
    expect(cedulaValida(c)).toBe(false);
  });
});
