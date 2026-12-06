package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * Testes de caracterização do comportamento legado
 * no fracionamento dos pedidos (RN-07 e RN-09).
 */
public class FracionamentoCaracterizacaoTest {

    @Test
    public void arredondamentoIndividualCriaCentavos() {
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
        assertEquals(3, resultado.getPedidos().size());

        for (Pedido pedido : resultado.getPedidos()) {
            assertEquals(
                    new BigDecimal("0.13"),
                    pedido.getValoresPorSku().get("LEI-0001"));
        }

        // Legado: cria um centavo em relação ao total
        // arredondado da linha do lote (0.38).
        assertEquals(
                new BigDecimal("0.39"),
                resultado.getTotalLote());
    }

    @Test
    public void freteDivididoIgualmenteEntreCompradores() {
        // Arrange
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

        // Act
        ResultadoRodada resultado = sistema.fecharRodada();

        // Assert
        assertEquals(3, resultado.getPedidos().size());

        for (Pedido pedido : resultado.getPedidos()) {
            assertEquals(
                    new BigDecimal("10.0"),
                    pedido.getFrete());
        }
    }

    @Test
    public void totalLoteDivergeDaSomaDosPedidos() {
        // Arrange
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

        // Act
        ResultadoRodada resultado = sistema.fecharRodada();

        // Assert
        BigDecimal somaPedidos = BigDecimal.ZERO;

        for (Pedido pedido : resultado.getPedidos()) {
            somaPedidos = somaPedidos.add(pedido.getTotal());
        }

        assertEquals(new BigDecimal("3.09"), somaPedidos);
        assertEquals(new BigDecimal("3.1"), resultado.getTotalLote());
    }

    @Test
    public void pedidosEmOrdemDeInsercaoComEscalasVariaveis() {
        // Arrange
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "10.00")
                .frete("0.00")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("caio", Map.of("LEI-0001", 1));
        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        sistema.receberLista("bia", Map.of("LEI-0001", 1));

        // Act
        ResultadoRodada resultado = sistema.fecharRodada();

        // Assert: ordem de inserção
        List<Pedido> pedidos = resultado.getPedidos();

        assertEquals(3, pedidos.size());
        assertEquals("caio", pedidos.get(0).getCompradorId());
        assertEquals("ana", pedidos.get(1).getCompradorId());
        assertEquals("bia", pedidos.get(2).getCompradorId());

        // Assert: escala monetária do legado
        for (Pedido pedido : pedidos) {
            assertEquals(new BigDecimal("10.0"),
                    pedido.getValoresPorSku().get("LEI-0001"));

            assertEquals(new BigDecimal("10.0"),
                    pedido.getSubtotal());

            assertEquals(new BigDecimal("0.0"),
                    pedido.getFrete());

            assertEquals(new BigDecimal("10.0"),
                    pedido.getTotal());
        }

        assertEquals(new BigDecimal("30.0"),
                resultado.getTotalLote());
    }
}