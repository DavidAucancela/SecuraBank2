package ec.coop.socios.socio;

import ec.coop.socios.common.ConflictoException;
import ec.coop.socios.common.RecursoNoEncontradoException;
import ec.coop.socios.socio.dto.ActualizarSocioRequest;
import ec.coop.socios.socio.dto.CrearSocioRequest;
import ec.coop.socios.socio.dto.SocioResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class SocioService {

    private final SocioRepository repo;
    private final Clock clock;

    @Transactional
    public SocioResponse crear(CrearSocioRequest req) {
        if (repo.existsByCedula(req.cedula())) {
            throw new ConflictoException("Ya existe un socio con cédula " + req.cedula());
        }
        Socio s = new Socio();
        s.setCedula(req.cedula());
        s.setNombres(req.nombres().trim());
        s.setApellidos(req.apellidos().trim());
        s.setEmail(req.email());
        s.setTelefono(req.telefono());
        s.setIngresosMensuales(req.ingresosMensuales());
        s.setFechaIngreso(LocalDate.now(clock));
        s.setEstado(EstadoSocio.ACTIVO);
        return SocioResponse.de(repo.save(s));
    }

    @Transactional(readOnly = true)
    public SocioResponse obtener(Long id) {
        return SocioResponse.de(buscar(id));
    }

    @Transactional(readOnly = true)
    public SocioResponse obtenerPorCedula(String cedula) {
        return repo.findByCedula(cedula).map(SocioResponse::de)
                .orElseThrow(() -> new RecursoNoEncontradoException("Socio con cédula " + cedula + " no existe"));
    }

    @Transactional(readOnly = true)
    public Page<SocioResponse> listar(EstadoSocio estado, Pageable pageable) {
        Page<Socio> page = estado == null ? repo.findAll(pageable) : repo.findByEstado(estado, pageable);
        return page.map(SocioResponse::de);
    }

    @Transactional
    public SocioResponse actualizar(Long id, ActualizarSocioRequest req) {
        Socio s = buscar(id);
        s.setNombres(req.nombres().trim());
        s.setApellidos(req.apellidos().trim());
        s.setEmail(req.email());
        s.setTelefono(req.telefono());
        s.setIngresosMensuales(req.ingresosMensuales());
        // flush: la auditoría de JPA llena modificado_por al escribir, y la respuesta debe mostrarlo ya
        repo.saveAndFlush(s);
        return SocioResponse.de(s);
    }

    /** Baja lógica: en una cooperativa no se borra la historia del socio. */
    @Transactional
    public void inactivar(Long id) {
        buscar(id).setEstado(EstadoSocio.INACTIVO);
    }

    @Transactional
    public SocioResponse activar(Long id) {
        Socio s = buscar(id);
        s.setEstado(EstadoSocio.ACTIVO);
        repo.saveAndFlush(s);
        return SocioResponse.de(s);
    }

    private Socio buscar(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Socio " + id + " no existe"));
    }
}
