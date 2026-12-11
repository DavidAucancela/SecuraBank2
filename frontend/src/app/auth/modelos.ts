/** Roles de las personas. ADMIN puede todo lo de ASESOR. */
export type Rol = 'ADMIN' | 'ASESOR' | 'INVITADO';

export interface UsuarioSesion {
  id: number;
  usuario: string;
  nombre: string;
  roles: Rol[];
  debeCambiarContrasena: boolean;
}

export interface SesionResponse {
  accessToken: string;
  tipo: 'Bearer';
  expiraEn: string;
  sesionExpiraEn: string;
  usuario: UsuarioSesion;
}

export interface Usuario {
  id: number;
  usuario: string;
  nombre: string;
  email: string | null;
  roles: Rol[];
  activo: boolean;
  debeCambiarContrasena: boolean;
  /** Solo si está bloqueado ahora. */
  bloqueadoHasta: string | null;
  ultimoAcceso: string | null;
  creadoEn: string;
}

export interface UsuarioForm {
  usuario: string;
  nombre: string;
  email: string | null;
  roles: Rol[];
}

export interface ContrasenaTemporal {
  usuario: Usuario;
  contrasenaTemporal: string;
}

export type TipoEvento =
  | 'INGRESO_EXITOSO' | 'INGRESO_FALLIDO' | 'CUENTA_BLOQUEADA' | 'INGRESO_RECHAZADO_POR_BLOQUEO'
  | 'SESION_CERRADA' | 'SESION_REUTILIZADA' | 'CONTRASENA_CAMBIADA' | 'CAMBIO_CONTRASENA_FALLIDO' | 'CONTRASENA_RESTABLECIDA'
  | 'USUARIO_CREADO' | 'USUARIO_ACTUALIZADO' | 'USUARIO_DESBLOQUEADO' | 'USUARIO_INACTIVADO'
  | 'USUARIO_ACTIVADO' | 'CLIENTE_RECHAZADO';

export interface EventoAcceso {
  id: number;
  fecha: string;
  tipo: TipoEvento;
  usuario: string | null;
  actor: string | null;
  ip: string | null;
  detalle: string | null;
}

/** Una sesión abierta del usuario (un equipo o navegador). */
export interface SesionAbierta {
  id: string;
  iniciada: string;
  ultimaActividad: string;
  expiraEn: string;
  ip: string | null;
  agente: string | null;
  /** La de este navegador. */
  actual: boolean;
}
