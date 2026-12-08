package ec.coop.socios.cuenta.dto;

import jakarta.validation.constraints.NotNull;

public record AbrirCuentaRequest(@NotNull Long socioId) {}
