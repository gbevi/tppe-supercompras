package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

@RunWith(Parameterized.class)
public class ArredondamentoCaracterizacaoTest {

        @Parameterized.Parameters(name = "{0}")
        public static Object[][] dados() {
        return new Object[][] {
                {"Rateio de 38 centavos", "0.125", "0.13", "0.13", "0.12", "0.38"},
                {"Rateio de 37 centavos", "0.124", "0.13", "0.12", "0.12", "0.37"},
                {"Rateio de 75 centavos", "0.250", "0.25", "0.25", "0.25", "0.75"}
        };
        }

        private final String precoUnitario;
        private final Map<String, BigDecimal> valoresEsperados;
        private final BigDecimal totalLoteEsperado;

        public ArredondamentoCaracterizacaoTest(
                String cenario,
                String precoUnitario,
                String valorAna,
                String valorBia,
                String valorCaio,
                String totalLoteEsperado) {

                this.precoUnitario = precoUnitario;

                this.valoresEsperados = Map.of(
                        "ana", new BigDecimal(valorAna),
                        "bia", new BigDecimal(valorBia),
                        "caio", new BigDecimal(valorCaio));

                this.totalLoteEsperado =
                        new BigDecimal(totalLoteEsperado);
        }

    @Test
    public void verificaRateioDosCentavosDaLinha() {
        // Arrange
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", precoUnitario)
                .frete("0.00")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        sistema.receberLista("bia", Map.of("LEI-0001", 1));
        sistema.receberLista("caio", Map.of("LEI-0001", 1));

        // Act
        ResultadoRodada resultado = sistema.fecharRodada();

        // Assert
        assertEquals(3, resultado.getPedidos().size());

        for (Pedido pedido : resultado.getPedidos()) {
                assertEquals(
                        valoresEsperados.get(pedido.getCompradorId()),
                        pedido.getValoresPorSku().get("LEI-0001"));
        }

        assertEquals(
                totalLoteEsperado,
                resultado.getTotalLote());
    }
}