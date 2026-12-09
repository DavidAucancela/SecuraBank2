package ec.coop.creditos.pago;

/**
 * PENDIENTE: registrado, débito en curso o resultado incierto (lo retoma el reconciliador).
 * CONFIRMADO: débito aplicado y cuota pagada.
 * FALLIDO: el débito fue rechazado (p. ej. saldo insuficiente); no se movió dinero.
 * REVERSADO: el débito se aplicó pero no se pudo registrar el pago; se devolvió el dinero.
 */
public enum EstadoPago { PENDIENTE, CONFIRMADO, FALLIDO, REVERSADO }
