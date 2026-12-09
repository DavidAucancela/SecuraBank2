package ec.coop.creditos.credito;

import ec.coop.creditos.amortizacion.CalculadoraAmortizacion;
import ec.coop.creditos.amortizacion.MetodoAmortizacion;
import ec.coop.creditos.amortizacion.TablaAmortizacion;
import ec.coop.creditos.common.RecursoNoEncontradoException;
import ec.coop.creditos.common.ReglaNegocioException;
import ec.coop.creditos.credito.dto.*;
import ec.coop.creditos.producto.ProductoCredito;
import ec.coop.creditos.producto.ProductoCreditoRepository;
import ec.coop.creditos.reglas.DatosEvaluacion;
import ec.coop.creditos.reglas.EvaluadorReglas;
import ec.coop.creditos.reglas.ResultadoRegla;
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
import java.util.List;

@Service
@RequiredArgsConstructor
public class CreditoService {

    private final CreditoRepository creditos;
    private final ProductoCreditoRepository productos;
    private final CalculadoraAmortizacion calculadora;
    private final EvaluadorReglas evaluador;
    private final SociosClient socios;
    private final Clock clock;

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
        c.registrarEvaluacion(evaluar(c));
        return CreditoResponse.de(creditos.save(c));
    }

    @Transactional(readOnly = true)
    public CreditoResponse obtener(Long id) {
        return CreditoResponse.de(buscar(id));
    }

    @Transactional(readOnly = true)
    public Page<CreditoResponse> listar(Long socioId, EstadoCredito estado, Pageable pageable) {
        return creditos.buscar(socioId, estado, pageable).map(CreditoResponse::de);
    }

    /** Proyección desde hoy; en la Fase 4 se usará la fecha real de desembolso. */
    @Transactional(readOnly = true)
    public TablaResponse tablaAmortizacion(Long id) {
        Credito c = buscar(id);
        return TablaResponse.de(tabla(c.getMetodo(), c.getMonto(), c.getTasaAnual(), c.getPlazoMeses()));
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
        List<ResultadoRegla> resultados = evaluar(c);
        c.registrarEvaluacion(resultados);
        if (!EvaluadorReglas.todasCumplen(resultados)) {
            throw new ReglaNegocioException("El crédito no cumple las reglas de aprobación; revise la evaluación");
        }
        c.transicionar(EstadoCredito.APROBADO);
        c.setFechaResolucion(Instant.now(clock));
        return CreditoResponse.de(c);
    }

    @Transactional
    public CreditoResponse rechazar(Long id, RechazoRequest req) {
        Credito c = buscar(id);
        c.transicionar(EstadoCredito.RECHAZADO);
        c.setMotivoRechazo(req.motivo());
        c.setFechaResolucion(Instant.now(clock));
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
