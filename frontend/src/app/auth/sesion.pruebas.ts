import { SesionResponse, UsuarioSesion } from './modelos';

/** Utilidades para los tests de autenticación (sin dependencias de vitest). */
function base64url(o: object): string {
  return btoa(JSON.stringify(o)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
}

/** JWT con iat/exp reales; la firma no importa porque el frontend no la verifica. */
export function jwtDePrueba(segundos = 600, sub = 'asesor1'): string {
  const iat = Math.floor(Date.now() / 1000);
  return `${base64url({ alg: 'RS256' })}.${base64url({ sub, iat, exp: iat + segundos })}.firma`;
}

export function usuarioDePrueba(cambios: Partial<UsuarioSesion> = {}): UsuarioSesion {
  return { id: 2, usuario: 'asesor1', nombre: 'María López', roles: ['ASESOR'], debeCambiarContrasena: false, ...cambios };
}

export function sesionDePrueba(cambios: Partial<UsuarioSesion> = {}, token = jwtDePrueba()): SesionResponse {
  const ahora = Date.now();
  return {
    accessToken: token,
    tipo: 'Bearer',
    expiraEn: new Date(ahora + 600_000).toISOString(),
    sesionExpiraEn: new Date(ahora + 8 * 3_600_000).toISOString(),
    usuario: usuarioDePrueba(cambios),
  };
}
