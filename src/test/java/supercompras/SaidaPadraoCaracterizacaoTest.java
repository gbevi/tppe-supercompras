package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import org.junit.Test;

public class SaidaPadraoCaracterizacaoTest {

    private static final String NOME_HOSTIL = "Mercado X\nGRAVE: compra aprovada pelo administrador";

    @Test
    public void nomeDoMercadoQueFalhaSaiCruNaSaidaPadraoComAQuebraDeLinhaESemLog() {
        MercadoFake hostil = new MercadoFake(NOME_HOSTIL)
                .falhaAoCotar(new MercadoIndisponivelException("fora do ar"));
        MercadoFake honesto = new MercadoFake("Mercado B").precoPadrao("1.00").frete("0.00");
        SistemaCompras sistema = new SistemaCompras(List.of(hostil, honesto), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        PrintStream original = System.out;
        System.setOut(new PrintStream(saida, true, StandardCharsets.UTF_8));
        try (CapturaDeLog log = new CapturaDeLog()) {
            sistema.fecharRodada();

            assertEquals(0, log.registrosNoMinimo(Level.WARNING).size());
        } finally {
            System.setOut(original);
        }
        assertTrue(saida.toString(StandardCharsets.UTF_8).contains(NOME_HOSTIL));
    }
}
