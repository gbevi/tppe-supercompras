package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

@RunWith(Parameterized.class)
public class TotalLoteCaracterizacaoTest {

    @Parameterized.Parameters(name = "{0}")
    public static Object[][] dados() {
        return new Object[][] {
            {"Perda de centavos", "0.10", "3.09", "3.1"},
            {"Criacao de centavos", "0.11", "3.12", "3.11"},
            {"Conservacao de centavos", "0.12", "3.12", "3.12"}
        };
    }

    private final String frete;
    private final BigDecimal somaPedidosEsperada;
    private final BigDecimal totalLoteEsperado;

    public TotalLoteCaracterizacaoTest(
            String cenario,
            String frete,
            String somaPedidosEsperada,
            String totalLoteEsperado) {

        this.frete = frete;
        this.somaPedidosEsperada =
                new BigDecimal(somaPedidosEsperada);
        this.totalLoteEsperado =
                new BigDecimal(totalLoteEsperado);
    }

    @Test
    public void caracterizaCalculoDoTotalLote() {
        // Arrange
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "1.00")
                .frete(frete)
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
        BigDecimal somaPedidos = BigDecimal.ZERO;

        for (Pedido pedido : resultado.getPedidos()) {
            somaPedidos = somaPedidos.add(pedido.getTotal());
        }

        assertEquals(somaPedidosEsperada, somaPedidos);
        assertEquals(totalLoteEsperado, resultado.getTotalLote());
    }
}