package ec.coop.auth.sesion;

import java.time.Instant;

public record TokenEmitido(String valor, Instant expira) {}
