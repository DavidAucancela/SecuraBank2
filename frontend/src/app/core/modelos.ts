/** Page de Spring Data serializada como PagedModel (VIA_DTO). */
export interface Pagina<T> {
  content: T[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}

export type EstadoSocio = 'ACTIVO' | 'INACTIVO';
export interface Socio {
  id: number;
  cedula: string;
  nombres: string;
  apellidos: string;
  email: string | null;
  telefono: string | null;
  ingresosMensuales: number;
  fechaIngreso: string;
  estado: EstadoSocio;
  creadoPor: string | null;
  modificadoPor: string | null;
}
export type SocioForm = Omit<Socio, 'id' | 'fechaIngreso' | 'estado' | 'creadoPor' | 'modificadoPor'>;

export interface Cuenta {
  id: number;
  numeroCuenta: string;
  socioId: number;
  saldo: number;
  estado: 'ACTIVA' | 'CERRADA';
  fechaApertura: string;
  abiertaPor: string | null;
}
export type TipoMovimiento =
  | 'DEPOSITO' | 'DESEMBOLSO_CREDITO' | 'RETIRO' | 'PAGO_CREDITO' | 'REVERSO_CREDITO' | 'REVERSO_DEBITO';
export interface Movimiento {
  id: number;
  cuentaId: number;
  tipo: TipoMovimiento;
  monto: number;
  saldoResultante: number;
  transaccionId: string;
  descripcion: string | null;
  reversado: boolean;
  fecha: string;
  registradoPor: string | null;
}

export interface Producto {
  id: number;
  codigo: string;
  nombre: string;
  tasaAnual: number;
  montoMinimo: number;
  montoMaximo: number;
  plazoMinimo: number;
  plazoMaximo: number;
}
export type Metodo = 'FRANCES' | 'ALEMAN';
export type EstadoCredito = 'SOLICITADO' | 'APROBADO' | 'RECHAZADO' | 'DESEMBOLSADO' | 'CANCELADO';
export interface ResultadoRegla { regla: string; cumple: boolean; detalle: string; }
export interface Credito {
  id: number;
  socioId: number;
  cuentaId: number;
  producto: string;
  monto: number;
  tasaAnual: number;
  plazoMeses: number;
  metodo: Metodo;
  cuotaMaxima: number;
  estado: EstadoCredito;
  cumpleReglas: boolean;
  evaluacion: ResultadoRegla[];
  motivoRechazo: string | null;
  fechaSolicitud: string;
  fechaResolucion: string | null;
  fechaDesembolso: string | null;
  /** Quién hizo cada paso (nombre de usuario); null en lo anterior a la auditoría. */
  solicitadoPor: string | null;
  resueltoPor: string | null;
  desembolsadoPor: string | null;
}
/** Resultado de evaluar una solicitud sin registrarla. */
export interface EvaluacionPrevia {
  cumpleReglas: boolean;
  evaluacion: ResultadoRegla[];
  cuotaMaxima: number;
}
export interface ResumenCreditos {
  porEstado: Record<EstadoCredito, number>;
  carteraVigente: number;
  montoPorDecidir: number;
  pagosPendientes: number;
}
export interface Simulacion {
  productoId: number;
  monto: number;
  plazoMeses: number;
  metodo: Metodo;
}
export interface Solicitud extends Simulacion { socioId: number; cuentaId: number; }
export interface CuotaProyectada {
  numero: number;
  fechaVencimiento: string;
  capital: number;
  interes: number;
  total: number;
  saldoCapital: number;
}
export interface Tabla {
  metodo: Metodo;
  monto: number;
  tasaAnual: number;
  plazoMeses: number;
  cuotaMaxima: number;
  totalInteres: number;
  totalPagar: number;
  cuotas: CuotaProyectada[];
}
export interface Cuota extends CuotaProyectada { estado: 'PENDIENTE' | 'PAGADA'; fechaPago: string | null; }
export type EstadoPago = 'PENDIENTE' | 'CONFIRMADO' | 'FALLIDO' | 'REVERSADO';
export interface Pago {
  id: number;
  creditoId: number;
  numeroCuota: number;
  transaccionId: string;
  monto: number;
  estado: EstadoPago;
  detalle: string | null;
  registradoPor: string | null;
  creadoEn: string;
  actualizadoEn: string;
}
