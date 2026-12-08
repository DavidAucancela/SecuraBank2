package ec.coop.socios.cuenta;

import ec.coop.socios.common.ConflictoException;
import ec.coop.socios.common.RecursoNoEncontradoException;
import ec.coop.socios.common.ReglaNegocioException;
import ec.coop.socios.cuenta.dto.*;
import ec.coop.socios.socio.EstadoSocio;
import ec.coop.socios.socio.Socio;
import ec.coop.socios.socio.SocioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CuentaService {

    static final Set<TipoMovimiento> TIPOS_DEPOSITO = EnumSet.of(TipoMovimiento.DEPOSITO, TipoMovimiento.DESEMBOLSO_CREDITO);
    static final Set<TipoMovimiento> TIPOS_RETIRO = EnumSet.of(TipoMovimiento.RETIRO, TipoMovimiento.PAGO_CREDITO);

    private final CuentaAhorroRepository cuentas;
    private final MovimientoRepository movimientos;
    private final SocioRepository socios;
    private final Clock clock;

    @Transactional
    public CuentaResponse abrir(AbrirCuentaRequest req) {
        Socio socio = socios.findById(req.socioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Socio " + req.socioId() + " no existe"));
        if (socio.getEstado() != EstadoSocio.ACTIVO) {
            throw new ReglaNegocioException("Solo un socio activo puede abrir una cuenta");
        }
        CuentaAhorro c = new CuentaAhorro();
        c.setSocio(socio);
        c.setEstado(EstadoCuenta.ACTIVA);
        c.setFechaApertura(LocalDate.now(clock));
        cuentas.saveAndFlush(c);
        // Número derivado del id: único y sin colisiones. Prefijo 40 = ahorro a la vista.
        c.setNumeroCuenta(String.format("40%08d", c.getId()));
        return CuentaResponse.de(c);
    }

    @Transactional(readOnly = true)
    public CuentaResponse obtener(Long id) {
        return CuentaResponse.de(buscar(id));
    }

    @Transactional(readOnly = true)
    public List<CuentaResponse> listarPorSocio(Long socioId) {
        return cuentas.findBySocioIdOrderByIdAsc(socioId).stream().map(CuentaResponse::de).toList();
    }

    @Transactional
    public CuentaResponse cerrar(Long id) {
        CuentaAhorro c = cuentas.findByIdParaActualizar(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Cuenta " + id + " no existe"));
        if (c.getSaldo().signum() != 0) {
            throw new ReglaNegocioException("Solo se puede cerrar una cuenta con saldo cero");
        }
        c.setEstado(EstadoCuenta.CERRADA);
        return CuentaResponse.de(c);
    }

    @Transactional
    public MovimientoResponse depositar(Long cuentaId, OperacionRequest req) {
        return operar(cuentaId, req, TipoMovimiento.DEPOSITO, TIPOS_DEPOSITO);
    }

    @Transactional
    public MovimientoResponse retirar(Long cuentaId, OperacionRequest req) {
        return operar(cuentaId, req, TipoMovimiento.RETIRO, TIPOS_RETIRO);
    }

    /**
     * Compensación de la saga: aplica el movimiento contrario y marca el original.
     * Idempotente por transaccionId, igual que las demás operaciones.
     */
    @Transactional
    public MovimientoResponse reversar(Long cuentaId, ReversoRequest req) {
        CuentaAhorro cuenta = bloquear(cuentaId);

        var previo = movimientos.findByTransaccionId(req.transaccionId());
        if (previo.isPresent()) {
            return MovimientoResponse.de(validarRepeticion(previo.get(), cuentaId, null, null));
        }

        Movimiento original = movimientos.findByTransaccionId(req.transaccionOriginalId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Transacción " + req.transaccionOriginalId() + " no existe"));
        if (!original.getCuenta().getId().equals(cuentaId)) {
            throw new ReglaNegocioException("La transacción original no pertenece a esta cuenta");
        }
        if (original.getTipo().esReverso()) {
            throw new ReglaNegocioException("No se puede reversar un reverso");
        }
        if (original.isReversado()) {
            throw new ConflictoException("La transacción " + req.transaccionOriginalId() + " ya fue reversada");
        }

        TipoMovimiento tipo = original.getTipo().suma() ? TipoMovimiento.REVERSO_DEBITO : TipoMovimiento.REVERSO_CREDITO;
        String descripcion = "Reverso de " + original.getTransaccionId()
                + (req.motivo() != null ? ": " + req.motivo() : "");
        Movimiento m = registrar(cuenta, tipo, original.getMonto(), req.transaccionId(), descripcion);
        original.setReversado(true);
        return MovimientoResponse.de(m);
    }

    @Transactional(readOnly = true)
    public Page<MovimientoResponse> movimientos(Long cuentaId, Pageable pageable) {
        buscar(cuentaId);
        return movimientos.findByCuentaId(cuentaId, pageable).map(MovimientoResponse::de);
    }

    private MovimientoResponse operar(Long cuentaId, OperacionRequest req,
                                      TipoMovimiento porDefecto, Set<TipoMovimiento> permitidos) {
        TipoMovimiento tipo = req.tipo() == null ? porDefecto : req.tipo();
        if (!permitidos.contains(tipo)) {
            throw new ReglaNegocioException("Tipo " + tipo + " no permitido en esta operación");
        }

        // El bloqueo va primero: dos reintentos simultáneos con el mismo transaccionId
        // se serializan aquí, y el segundo encuentra el movimiento ya registrado.
        CuentaAhorro cuenta = bloquear(cuentaId);

        var previo = movimientos.findByTransaccionId(req.transaccionId());
        if (previo.isPresent()) {
            return MovimientoResponse.de(validarRepeticion(previo.get(), cuentaId, tipo, req.monto()));
        }
        return MovimientoResponse.de(registrar(cuenta, tipo, req.monto(), req.transaccionId(), req.descripcion()));
    }

    /** Un reintento debe ser idéntico al original; si no, es un uso indebido del transaccionId. */
    private Movimiento validarRepeticion(Movimiento previo, Long cuentaId, TipoMovimiento tipo, BigDecimal monto) {
        boolean igual = previo.getCuenta().getId().equals(cuentaId)
                && (tipo == null || previo.getTipo() == tipo)
                && (monto == null || previo.getMonto().compareTo(monto) == 0);
        if (!igual) {
            throw new ConflictoException("transaccionId " + previo.getTransaccionId()
                    + " ya se usó con otros datos");
        }
        return previo;
    }

    private Movimiento registrar(CuentaAhorro cuenta, TipoMovimiento tipo, BigDecimal monto,
                                 String transaccionId, String descripcion) {
        monto = monto.setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal saldo = cuenta.aplicar(tipo, monto);
        Movimiento m = new Movimiento();
        m.setCuenta(cuenta);
        m.setTipo(tipo);
        m.setMonto(monto);
        m.setSaldoResultante(saldo);
        m.setTransaccionId(transaccionId);
        m.setDescripcion(descripcion);
        m.setFecha(Instant.now(clock).truncatedTo(ChronoUnit.SECONDS));
        return movimientos.save(m);
    }

    private CuentaAhorro bloquear(Long id) {
        return cuentas.findByIdParaActualizar(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Cuenta " + id + " no existe"));
    }

    private CuentaAhorro buscar(Long id) {
        return cuentas.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Cuenta " + id + " no existe"));
    }
}
