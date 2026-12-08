package ec.coop.socios.cuenta;

/**
 * Cada tipo sabe si suma (crédito) o resta (débito) al saldo.
 * DESEMBOLSO_CREDITO y PAGO_CREDITO los usa el servicio de créditos.
 */
public enum TipoMovimiento {
    DEPOSITO(true),
    DESEMBOLSO_CREDITO(true),
    RETIRO(false),
    PAGO_CREDITO(false),
    REVERSO_CREDITO(true),   // compensa un débito
    REVERSO_DEBITO(false);   // compensa un crédito

    private final boolean suma;

    TipoMovimiento(boolean suma) { this.suma = suma; }

    public boolean suma() { return suma; }

    public boolean esReverso() { return this == REVERSO_CREDITO || this == REVERSO_DEBITO; }
}
