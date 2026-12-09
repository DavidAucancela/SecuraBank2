package ec.coop.creditos.pago;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Las propiedades que lee el reconciliador deben existir en application.yml; si no, se usan los valores por defecto y la configuración se ignora. */
class ReconciliadorConfigTest {

    private static final Pattern CLAVE = Pattern.compile("\\$\\{([^:}]+)");

    @Test
    void lasPropiedadesDelReconciliadorEstanDefinidasEnApplicationYml() throws Exception {
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        Properties props = yaml.getObject();

        String intervalo = ReconciliadorPagos.class.getMethod("reconciliar")
                .getAnnotation(Scheduled.class).fixedDelayString();
        String antiguedad = ReconciliadorPagos.class.getDeclaredField("antiguedadSegundos")
                .getAnnotation(Value.class).value();

        for (String expr : new String[]{intervalo, antiguedad}) {
            Matcher m = CLAVE.matcher(expr);
            assertTrue(m.find(), expr);
            assertTrue(props.containsKey(m.group(1)), "falta " + m.group(1) + " en application.yml");
        }
    }
}
