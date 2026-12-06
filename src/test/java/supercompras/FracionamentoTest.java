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

    @Test
    public void distribuiFreteProporcionalmenteAoSubtotal() {
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "10.00")
                .frete("30.00")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        sistema.receberLista("bia", Map.of("LEI-0001", 2));
        sistema.receberLista("caio", Map.of("LEI-0001", 3));

        ResultadoRodada resultado = sistema.fecharRodada();

        Map<String, BigDecimal> fretesEsperados = Map.of(
                "ana", new BigDecimal("5.00"),
                "bia", new BigDecimal("10.00"),
                "caio", new BigDecimal("15.00"));

        for (Pedido pedido : resultado.getPedidos()) {
            assertEquals(
                    fretesEsperados.get(pedido.getCompradorId()),
                    pedido.getFrete());
        }
    }

    @Test
    public void conservaTotalDosPedidosComFreteFracionado() {
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "1.00")
                .frete("0.10")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        sistema.receberLista("bia", Map.of("LEI-0001", 1));
        sistema.receberLista("caio", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        BigDecimal soma = BigDecimal.ZERO;

        for (Pedido pedido : resultado.getPedidos()) {
            soma = soma.add(pedido.getTotal());
        }

        assertEquals(new BigDecimal("3.10"), soma);
        assertEquals(new BigDecimal("3.10"), resultado.getTotalLote());
    }

    @Test
    public void devolvePedidosOrdenadosPorIdentificadorDoComprador() {
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "10.00")
                .frete("0.00")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("caio", Map.of("LEI-0001", 1));
        sistema.receberLista("bia", Map.of("LEI-0001", 1));
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        List<String> compradores = resultado.getPedidos()
                .stream()
                .map(Pedido::getCompradorId)
                .toList();

        assertEquals(
                List.of("ana", "bia", "caio"),
                compradores);
    }
}