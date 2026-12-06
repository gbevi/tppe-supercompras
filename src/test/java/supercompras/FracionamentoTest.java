package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class FracionamentoTest {

    @Test
    public void conservaCentavosDaLinhaDoLote() {
        // Arrange
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "0.125")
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
        BigDecimal soma = BigDecimal.ZERO;

        for (Pedido pedido : resultado.getPedidos()) {
            soma = soma.add(
                    pedido.getValoresPorSku().get("LEI-0001"));
        }

        assertEquals(new BigDecimal("0.38"), soma);
    }
}