package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import org.junit.Test;

public class LogSeguroAtaqueTest {

    private static final String LINHA_FORJADA = "GRAVE: compra aprovada pelo administrador";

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
}
