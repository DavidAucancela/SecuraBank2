package ec.coop.socios.socio.dto;

import ec.coop.socios.socio.EstadoSocio;
import ec.coop.socios.socio.Socio;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SocioResponse(
        Long id, String cedula, String nombres, String apellidos, String email,
        String telefono, BigDecimal ingresosMensuales, LocalDate fechaIngreso, EstadoSocio estado,
        String creadoPor, String modificadoPor
) {
    public static SocioResponse de(Socio s) {
        return new SocioResponse(s.getId(), s.getCedula(), s.getNombres(), s.getApellidos(),
                s.getEmail(), s.getTelefono(), s.getIngresosMensuales(), s.getFechaIngreso(), s.getEstado(),
                s.getCreadoPor(), s.getModificadoPor());
    }
}
