package ec.coop.creditos.seguridad;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * Quién está haciendo la operación: el claim {@code sub} del token (el nombre de usuario).
 * Fuera de una petición (el reconciliador, por ejemplo) no hay actor y devuelve vacío: el registro queda
 * sin autor en lugar de atribuirse a nadie.
 */
public final class Actor {

    private Actor() {}

    public static Optional<String> actual() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || "anonymousUser".equals(a.getName())) return Optional.empty();
        String nombre = a.getName();
        return nombre == null || nombre.isBlank() ? Optional.empty() : Optional.of(nombre);
    }
}
