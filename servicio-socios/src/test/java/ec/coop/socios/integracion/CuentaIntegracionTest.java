package ec.coop.socios.integracion;

import ec.coop.socios.common.ReglaNegocioException;
import ec.coop.socios.cuenta.CuentaService;
import ec.coop.socios.cuenta.dto.AbrirCuentaRequest;
import ec.coop.socios.cuenta.dto.OperacionRequest;
import ec.coop.socios.socio.SocioService;
import ec.coop.socios.socio.dto.CrearSocioRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Con MySQL real (Testcontainers): migraciones Flyway, bloqueo pesimista e idempotencia
 * sobre la restricción UNIQUE de transaccion_id. Lo que los tests con mocks no pueden probar.
 */
@SpringBootTest
@Testcontainers
class CuentaIntegracionTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired SocioService socios;
    @Autowired CuentaService cuentas;

    private Long cuentaConSaldo(String cedula, String saldo) {
        Long socioId = socios.crear(new CrearSocioRequest(cedula, "Ana", "Pérez", null, null,
                new BigDecimal("1000"))).id();
        Long cuentaId = cuentas.abrir(new AbrirCuentaRequest(socioId)).id();
        cuentas.depositar(cuentaId, op(UUID.randomUUID().toString(), saldo));
        return cuentaId;
    }

    private static OperacionRequest op(String tx, String monto) {
        return new OperacionRequest(tx, new BigDecimal(monto), null, null);
    }

    @Test
    void retirosConcurrentesNuncaDejanSaldoNegativo() throws Exception {
        Long cuentaId = cuentaConSaldo("1710034065", "100.00");

        // 10 retiros simultáneos de 30: solo caben 3
        ExecutorService pool = Executors.newFixedThreadPool(10);
        List<Callable<Boolean>> tareas = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            tareas.add(() -> {
                try {
                    cuentas.retirar(cuentaId, op(UUID.randomUUID().toString(), "30.00"));
                    return true;
                } catch (ReglaNegocioException e) {
                    return false;
                }
            });
        }
        long exitosos = 0;
        for (Future<Boolean> f : pool.invokeAll(tareas)) if (f.get()) exitosos++;
        pool.shutdown();

        assertEquals(3, exitosos);
        assertEquals(0, new BigDecimal("10.00").compareTo(cuentas.obtener(cuentaId).saldo()));
    }

    @Test
    void reintentosConcurrentesDelMismoRetiroDebitanUnaSolaVez() throws Exception {
        Long cuentaId = cuentaConSaldo("0926687856", "100.00");
        String tx = UUID.randomUUID().toString();

        ExecutorService pool = Executors.newFixedThreadPool(5);
        List<Callable<Long>> tareas = new ArrayList<>();
        for (int i = 0; i < 5; i++) tareas.add(() -> cuentas.retirar(cuentaId, op(tx, "40.00")).id());
        List<Long> ids = new ArrayList<>();
        for (Future<Long> f : pool.invokeAll(tareas)) ids.add(f.get());
        pool.shutdown();

        assertEquals(1, ids.stream().distinct().count(), "todos los reintentos devuelven el mismo movimiento");
        assertEquals(0, new BigDecimal("60.00").compareTo(cuentas.obtener(cuentaId).saldo()));
    }
}
