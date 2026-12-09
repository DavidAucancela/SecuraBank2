package ec.coop.creditos.amortizacion;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CuotaProyectada(int numero, LocalDate fechaVencimiento, BigDecimal capital,
                              BigDecimal interes, BigDecimal total, BigDecimal saldoCapital) {}
