package ec.coop.creditos.credito;

import ec.coop.creditos.reglas.Regla;
import ec.coop.creditos.reglas.ResultadoRegla;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EvaluacionRegla {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private Regla regla;

    @Column(nullable = false)
    private boolean cumple;

    @Column(nullable = false, length = 255)
    private String detalle;

    public EvaluacionRegla(ResultadoRegla r) {
        this.regla = r.regla();
        this.cumple = r.cumple();
        this.detalle = r.detalle().length() > 255 ? r.detalle().substring(0, 255) : r.detalle();
    }
}
