import { tonoDe } from './chip-estado';

describe('tonoDe', () => {
  it('da tono y etiqueta legible a los estados conocidos', () => {
    expect(tonoDe('SOLICITADO')).toEqual(['aviso', 'Solicitado']);
    expect(tonoDe('RECHAZADO')).toEqual(['peligro', 'Rechazado']);
    expect(tonoDe('DESEMBOLSADO')).toEqual(['accion', 'Desembolsado']);
  });
  it('un estado nuevo se muestra neutro y legible en lugar de romper', () => {
    expect(tonoDe('EN_MORA')).toEqual(['neutro', 'En mora']);
  });
});
