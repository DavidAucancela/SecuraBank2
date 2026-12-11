/**
 * Resume un User-Agent en navegador y sistema («Chrome 157 · macOS»); el texto completo puede ir en un title.
 * Si el texto no parece un User-Agent (p. ej. otro detalle de la bitácora), lo devuelve tal cual.
 */
export function resumirAgente(texto: string): string {
  if (!/^[\w.-]+\/\d/.test(texto)) return texto;
  const version = (re: RegExp) => texto.match(re)?.[1]?.split('.')[0] ?? '';
  const navegador =
    /Edg\//.test(texto) ? `Edge ${version(/Edg\/([\d.]+)/)}`
    : /OPR\//.test(texto) ? `Opera ${version(/OPR\/([\d.]+)/)}`
    : /Firefox\//.test(texto) ? `Firefox ${version(/Firefox\/([\d.]+)/)}`
    : /Chrome\//.test(texto) ? `Chrome ${version(/Chrome\/([\d.]+)/)}`
    : /Version\/.*Safari\//.test(texto) ? `Safari ${version(/Version\/([\d.]+)/)}`
    : texto.split(' ')[0]!.replace('/', ' ');
  const sistema =
    /Windows/.test(texto) ? 'Windows'
    : /iPhone|iPad/.test(texto) ? 'iOS'
    : /Android/.test(texto) ? 'Android'
    : /Mac OS X/.test(texto) ? 'macOS'
    : /Linux/.test(texto) ? 'Linux'
    : '';
  return sistema ? `${navegador} · ${sistema}` : navegador;
}
