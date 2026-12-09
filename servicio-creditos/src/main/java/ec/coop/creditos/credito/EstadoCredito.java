package ec.coop.creditos.credito;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Máquina de estados del crédito. Las transiciones válidas están declaradas en un solo lugar:
 * SOLICITADO → APROBADO | RECHAZADO, APROBADO → DESEMBOLSADO, DESEMBOLSADO → CANCELADO.
 */
public enum EstadoCredito {
    SOLICITADO, APROBADO, RECHAZADO, DESEMBOLSADO, CANCELADO;

    private static final Map<EstadoCredito, Set<EstadoCredito>> TRANSICIONES = Map.of(
            SOLICITADO, EnumSet.of(APROBADO, RECHAZADO),
            APROBADO, EnumSet.of(DESEMBOLSADO),
            DESEMBOLSADO, EnumSet.of(CANCELADO),
            RECHAZADO, EnumSet.noneOf(EstadoCredito.class),
            CANCELADO, EnumSet.noneOf(EstadoCredito.class));

    public boolean puedePasarA(EstadoCredito destino) {
        return TRANSICIONES.get(this).contains(destino);
    }

    public boolean esFinal() {
        return TRANSICIONES.get(this).isEmpty();
    }
}
