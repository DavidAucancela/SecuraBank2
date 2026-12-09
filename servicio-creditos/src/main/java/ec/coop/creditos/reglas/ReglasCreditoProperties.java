package ec.coop.creditos.reglas;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;

/** Parámetros de las reglas de aprobación, leídos de application.yml (prefijo creditos.reglas). */
@Validated
@ConfigurationProperties(prefix = "creditos.reglas")
public record ReglasCreditoProperties(
        @Min(0) int antiguedadMinimaMeses,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal porcentajeEncaje,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal porcentajeMaximoCuotaIngresos
) {}
