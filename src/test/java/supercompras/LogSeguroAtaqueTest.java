package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import org.junit.Test;

public class LogSeguroAtaqueTest {

    private static final String LINHA_FORJADA = "GRAVE: compra aprovada pelo administrador";
    private static final String LOGIN_FORJADO = "INFO: login ok";

    @Test
    public void nomeDeMercadoHostilNaoQuebraALinhaDoLogNemVaiCruParaASaidaPadrao() {
        MercadoFake hostil = new MercadoFake("Mercado X\n" + LINHA_FORJADA)
                .falhaAoCotar(new MercadoIndisponivelException("fora do ar"));
        MercadoFake honesto = new MercadoFake("Mercado B").precoPadrao("1.00").frete("0.00");
        SistemaCompras sistema = new SistemaCompras(List.of(hostil, honesto), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        PrintStream original = System.out;
        System.setOut(new PrintStream(saida, true, StandardCharsets.UTF_8));
        try (CapturaDeLog log = new CapturaDeLog()) {
            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("Mercado B", resultado.getMercadoVencedor());
            assertTrue(log.registrosNoMinimo(Level.WARNING).size() >= 1);
            assertTrue(log.todosEmUmaLinha());
        } finally {
            System.setOut(original);
        }
        assertFalse(saida.toString(StandardCharsets.UTF_8).contains(LINHA_FORJADA));
    }

    @Test
    public void loginForjadoNoIdentificadorNaoGeraLinhaForjada() {
        SistemaCompras sistema = new SistemaCompras(
                List.of(new MercadoFake("Mercado A").precoPadrao("1.00")), new RepositorioEmMemoria());

        try (CapturaDeLog log = new CapturaDeLog()) {
            assertThrows(EntradaInvalidaException.class,
                    () -> sistema.receberLista("ana\n" + LOGIN_FORJADO, Map.of("LEI-0001", 1)));

            assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
            assertTrue(log.todosEmUmaLinha());
            assertTrue(log.nenhumContem(LOGIN_FORJADO));
        }
    }

    @Test
    public void nemOsParametrosDoRegistroCarregamAEntradaBruta() {
        Map<String, Integer> skuForjado = new LinkedHashMap<>();
        skuForjado.put("XSS-0001\n" + LOGIN_FORJADO, 1);
        SistemaCompras sistema = new SistemaCompras(
                List.of(new MercadoFake("Mercado A").precoPadrao("1.00")), new RepositorioEmMemoria());

        try (CapturaDeLog log = new CapturaDeLog()) {
            assertThrows(EntradaInvalidaException.class,
                    () -> sistema.receberLista("ana\n" + LOGIN_FORJADO, Map.of("LEI-0001", 1)));
            assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista("bia", skuForjado));

            assertEquals(2, log.registros().size());
            assertTrue(log.nenhumContem(LOGIN_FORJADO));
            for (LogRecord registro : log.registros()) {
                assertFalse(String.valueOf(registro.getMessage()).contains(LOGIN_FORJADO));
                Object[] parametros = registro.getParameters();
                for (int i = 0; parametros != null && i < parametros.length; i++) {
                    assertFalse(String.valueOf(parametros[i]).contains(LOGIN_FORJADO));
                }
            }
        }
    }
}
