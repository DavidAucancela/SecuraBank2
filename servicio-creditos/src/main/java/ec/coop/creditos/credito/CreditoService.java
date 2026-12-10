package ec.coop.creditos.credito;

import ec.coop.creditos.amortizacion.CalculadoraAmortizacion;
import ec.coop.creditos.amortizacion.MetodoAmortizacion;
import ec.coop.creditos.amortizacion.TablaAmortizacion;
import ec.coop.creditos.common.RecursoNoEncontradoException;
import ec.coop.creditos.common.ReglaNegocioException;
import ec.coop.creditos.credito.dto.*;
import ec.coop.creditos.producto.ProductoCredito;
import ec.coop.creditos.producto.ProductoCreditoRepository;
import ec.coop.creditos.pago.EstadoPago;
import ec.coop.creditos.reglas.DatosEvaluacion;
import ec.coop.creditos.reglas.EvaluadorReglas;
import ec.coop.creditos.reglas.ResultadoRegla;
import ec.coop.creditos.seguridad.Actor;
import ec.coop.creditos.socios.SociosClient;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CreditoService {

    private final CreditoRepository creditos;
    private final ProductoCreditoRepository productos;
    private final CalculadoraAmortizacion calculadora;
    private final EvaluadorReglas evaluador;
    private final SociosClient socios;
    private final Clock clock;
    private final ec.coop.creditos.pago.CuotaRepository cuotas;
    private final ec.coop.creditos.pago.PagoRepository pagos;
    private final org.springframework.transaction.support.TransactionTemplate tx;

    @Transactional(readOnly = true)
    public TablaResponse simular(SimulacionRequest req) {
        ProductoCredito p = productoValido(req.productoId(), req.monto(), req.plazoMeses());
        return TablaResponse.de(tabla(req.metodo(), req.monto(), p.getTasaAnual(), req.plazoMeses()));
    }

    /**
     * Registra la solicitud en estado SOLICITADO con la evaluación de reglas.
     * Si una regla falla la solicitud igual se guarda: el asesor la ve y la rechaza con un motivo.
     */
    @Transactional
    public CreditoResponse solicitar(SolicitudCreditoRequest req) {
        ProductoCredito p = productoValido(req.productoId(), req.monto(), req.plazoMeses());
        TablaAmortizacion t = tabla(req.metodo(), req.monto(), p.getTasaAnual(), req.plazoMeses());

        Credito c = new Credito();
        c.setSocioId(req.socioId());
        c.setCuentaId(req.cuentaId());
        c.setProducto(p);
        c.setMonto(t.monto());
        c.setTasaAnual(p.getTasaAnual());   // se congela la tasa vigente al solicitar
        c.setPlazoMeses(req.plazoMeses());
        c.setMetodo(req.metodo());
        c.setCuotaMaxima(t.cuotaMaxima());
        c.setFechaSolicitud(Instant.now(clock));
        c.setSolicitadoPor(Actor.actual().orElse(null));
        c.registrarEvaluacion(evaluar(c));
        return CreditoResponse.de(creditos.save(c));
    }

    /**
     * Evaluación previa (dry-run): corre las reglas con los datos actuales del socio y la cuenta, sin guardar nada.
     * Permite avisar al asesor antes de registrar una solicitud que ya se sabe que no cumple.
     */
    @Transactional(readOnly = true)
    public EvaluacionPreviaResponse evaluarPrevia(SolicitudCreditoRequest req) {
        ProductoCredito p = productoValido(req.productoId(), req.monto(), req.plazoMeses());
        TablaAmortizacion t = tabla(req.metodo(), req.monto(), p.getTasaAnual(), req.plazoMeses());
        Credito c = new Credito();   // nunca se guarda
        c.setSocioId(req.socioId());
        c.setCuentaId(req.cuentaId());
        c.setMonto(t.monto());
        c.setCuotaMaxima(t.cuotaMaxima());
        List<ResultadoRegla> resultados = evaluar(c);
        return new EvaluacionPreviaResponse(EvaluadorReglas.todasCumplen(resultados), resultados, t.cuotaMaxima());
    }

    /** Indicadores para el inicio: cuántos créditos hay en cada estado y cuánta cartera está colocada. */
    @Transactional(readOnly = true)
    public ResumenCreditosResponse resumen() {
        Map<EstadoCredito, Long> porEstado = new EnumMap<>(EstadoCredito.class);
        for (EstadoCredito e : EstadoCredito.values()) porEstado.put(e, 0L);
        BigDecimal carteraVigente = BigDecimal.ZERO;
        BigDecimal montoPorDecidir = BigDecimal.ZERO;
        for (Object[] fila : creditos.totalesPorEstado()) {
            EstadoCredito e = (EstadoCredito) fila[0];
            porEstado.put(e, (Long) fila[1]);
            if (e == EstadoCredito.DESEMBOLSADO) carteraVigente = (BigDecimal) fila[2];
            if (e == EstadoCredito.SOLICITADO) montoPorDecidir = (BigDecimal) fila[2];
        }
        return new ResumenCreditosResponse(porEstado, carteraVigente, montoPorDecidir,
                pagos.countByEstado(EstadoPago.PENDIENTE));
    }

    @Transactional(readOnly = true)
    public CreditoResponse obtener(Long id) {
        return CreditoResponse.de(buscar(id));
    }

    @Transactional(readOnly = true)
    public Page<CreditoResponse> listar(Long socioId, EstadoCredito estado, Pageable pageable) {
        return creditos.buscar(socioId, estado, pageable).map(CreditoResponse::de);
    }

    /** Proyección: desde la fecha de desembolso si ya se desembolsó, si no desde hoy. */
    @Transactional(readOnly = true)
    public TablaResponse tablaAmortizacion(Long id) {
        Credito c = buscar(id);
        LocalDate inicio = c.getFechaDesembolso() != null ? c.getFechaDesembolso() : LocalDate.now(clock);
        return TablaResponse.de(calculadora.calcular(c.getMetodo(), c.getMonto(), c.getTasaAnual(), c.getPlazoMeses(), inicio));
    }

    /**
     * Aprobación manual del asesor. Las reglas se vuelven a evaluar porque el saldo
     * o el estado del socio pudieron cambiar desde la solicitud.
     */
    @Transactional(noRollbackFor = ReglaNegocioException.class)   // conserva la evaluación aunque se niegue
    public CreditoResponse aprobar(Long id) {
        Credito c = buscar(id);
        if (c.getEstado() != EstadoCredito.SOLICITADO) {
            c.transicionar(EstadoCredito.APROBADO);   // lanza el error de transición inválida
        }
        exigirOtraPersona(c);
        List<ResultadoRegla> resultados = evaluar(c);
        c.registrarEvaluacion(resultados);
        if (!EvaluadorReglas.todasCumplen(resultados)) {
            throw new ReglaNegocioException("El crédito no cumple las reglas de aprobación; revise la evaluación");
        }
        c.transicionar(EstadoCredito.APROBADO);
        c.setFechaResolucion(Instant.now(clock));
        c.setResueltoPor(Actor.actual().orElse(null));
        return CreditoResponse.de(c);
    }

    @Transactional
    public CreditoResponse rechazar(Long id, RechazoRequest req) {
        Credito c = buscar(id);
        c.transicionar(EstadoCredito.RECHAZADO);
        c.setMotivoRechazo(req.motivo());
        c.setFechaResolucion(Instant.now(clock));
        c.setResueltoPor(Actor.actual().orElse(null));
        return CreditoResponse.de(c);
    }

    /**
     * Cuatro ojos: quien solicita un crédito no puede aprobarlo, ni siquiera un administrador. Rechazarlo sí
     * (retirar la propia solicitud no da ninguna ventaja). Los créditos anteriores a la auditoría no tienen
     * solicitante registrado y no se restringen.
     */
    private void exigirOtraPersona(Credito c) {
        String actor = Actor.actual().orElse(null);
        if (actor != null && actor.equals(c.getSolicitadoPor())) {
            throw new ReglaNegocioException(
                    "Quien solicita un crédito no puede aprobarlo: debe hacerlo otra persona autorizada");
        }
    }

    /**
     * Desembolso en dos pasos, sin transacción distribuida:
     *   1. [remoto] acreditar en la cuenta con un transaccionId fijo por crédito (CRED-{id}-DESEMBOLSO);
     *   2. [local]  pasar a DESEMBOLSADO y generar las cuotas con la fecha real.
     * Si el paso 1 no responde o el 2 falla, el crédito sigue APROBADO y basta con reintentar:
     * el servicio de cuentas reconoce el transaccionId y no acredita dos veces.
     * Llamar de nuevo sobre un crédito ya desembolsado devuelve el mismo resultado.
     */
    public CreditoResponse desembolsar(Long id) {
        Credito c = tx.execute(s -> buscar(id));
        if (c.getEstado() == EstadoCredito.DESEMBOLSADO || c.getEstado() == EstadoCredito.CANCELADO) {
            return tx.execute(s -> CreditoResponse.de(buscar(id)));   // idempotente
        }
        if (!c.getEstado().puedePasarA(EstadoCredito.DESEMBOLSADO)) {
            c.transicionar(EstadoCredito.DESEMBOLSADO);   // lanza el error de transición inválida
        }
        socios.acreditarDesembolso(c.getCuentaId(), "CRED-" + id + "-DESEMBOLSO", c.getMonto(),
                "Desembolso crédito " + id);
        return tx.execute(s -> completarDesembolso(id));
    }

    private CreditoResponse completarDesembolso(Long id) {
        Credito c = creditos.findByIdParaActualizar(id).orElseThrow();
        if (c.getEstado() == EstadoCredito.APROBADO) {
            c.transicionar(EstadoCredito.DESEMBOLSADO);
            c.setFechaDesembolso(LocalDate.now(clock));
            c.setDesembolsadoPor(Actor.actual().orElse(null));
            tabla(c.getMetodo(), c.getMonto(), c.getTasaAnual(), c.getPlazoMeses()).cuotas()
                    .forEach(p -> cuotas.save(new ec.coop.creditos.pago.Cuota(c, p)));
        }
        return CreditoResponse.de(c);
    }

    private List<ResultadoRegla> evaluar(Credito c) {
        SociosClient.SocioDto socio = socios.obtenerSocio(c.getSocioId());
        SociosClient.CuentaDto cuenta = socios.obtenerCuenta(c.getCuentaId());
        return evaluador.evaluar(new DatosEvaluacion(
                "ACTIVO".equals(socio.estado()),
                socio.fechaIngreso(),
                socio.ingresosMensuales(),
                "ACTIVA".equals(cuenta.estado()) && c.getSocioId().equals(cuenta.socioId()),
                cuenta.saldo(),
                c.getMonto(),
                c.getCuotaMaxima()));
    }

    private TablaAmortizacion tabla(MetodoAmortizacion metodo, BigDecimal monto, BigDecimal tasa, int plazo) {
        return calculadora.calcular(metodo, monto, tasa, plazo, LocalDate.now(clock));
    }

    private ProductoCredito productoValido(Long productoId, BigDecimal monto, int plazo) {
        ProductoCredito p = productos.findById(productoId)
                .filter(ProductoCredito::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto " + productoId + " no existe"));
        if (monto.compareTo(p.getMontoMinimo()) < 0 || monto.compareTo(p.getMontoMaximo()) > 0) {
            throw new ReglaNegocioException("El monto para %s debe estar entre %s y %s"
                    .formatted(p.getNombre(), p.getMontoMinimo(), p.getMontoMaximo()));
        }
        if (plazo < p.getPlazoMinimo() || plazo > p.getPlazoMaximo()) {
            throw new ReglaNegocioException("El plazo para %s debe estar entre %d y %d meses"
                    .formatted(p.getNombre(), p.getPlazoMinimo(), p.getPlazoMaximo()));
        }
        return p;
    }

    private Credito buscar(Long id) {
        return creditos.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Crédito " + id + " no existe"));
    }
}
