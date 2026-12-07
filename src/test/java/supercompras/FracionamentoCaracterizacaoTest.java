package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * Testes originalmente criados para caracterizar o comportamento legado
 * do fracionamento dos pedidos (issue #21).
 *
 * Atualizados na issue #23 para verificar a conformidade
 * com as regras RN-07 e RN-09.
 */
public class FracionamentoCaracterizacaoTest {

        @Test
        public void freteDivididoProporcionalmenteAoSubtotal() {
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
        public void pedidosOrdenadosPorCompradorComEscalaDois() {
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

                // Assert: ordem crescente de identificador conforme RN-09
                List<Pedido> pedidos = resultado.getPedidos();

                assertEquals(3, pedidos.size());
                assertEquals("ana", pedidos.get(0).getCompradorId());
                assertEquals("bia", pedidos.get(1).getCompradorId());
                assertEquals("caio", pedidos.get(2).getCompradorId());

                // Assert: escala monetária conforme RN-09
                for (Pedido pedido : pedidos) {
                assertEquals(new BigDecimal("10.00"),
                        pedido.getValoresPorSku().get("LEI-0001"));

                assertEquals(new BigDecimal("10.00"),
                        pedido.getSubtotal());

                assertEquals(new BigDecimal("0.00"),
                        pedido.getFrete());

                assertEquals(new BigDecimal("10.00"),
                        pedido.getTotal());
                }

                assertEquals(new BigDecimal("30.00"),
                        resultado.getTotalLote());
        }
}