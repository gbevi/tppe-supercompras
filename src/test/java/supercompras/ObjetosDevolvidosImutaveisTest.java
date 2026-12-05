package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

/**
 * RN-12: os objetos devolvidos ({@code getPedidos()}, {@code getItens()},
 * {@code getValoresPorSku()}) não podem ser alterados por quem os recebe.
 */
public class ObjetosDevolvidosImutaveisTest {

    private ResultadoRodada resultado;

    @Before
    public void fecharRodadaComDoisCompradores() {
        MercadoFake mercado = new MercadoFake("Mercado A")
                .preco("LEI-0001", "5.00")
                .preco("CAF-0003", "7.50")
                .frete("10.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());
        sistema.receberLista("ana", itens("LEI-0001", 2));
        sistema.receberLista("bia", itens("CAF-0003", 1));
        resultado = sistema.fecharRodada();
    }

    @Test
    public void listaDePedidosDoResultadoNaoPodeSerAlterada() {
        List<Pedido> pedidos = resultado.getPedidos();
        Pedido primeiro = pedidos.get(0);

        assertThrows(UnsupportedOperationException.class, () -> pedidos.add(primeiro));
        assertThrows(UnsupportedOperationException.class, () -> pedidos.remove(0));
        assertThrows(UnsupportedOperationException.class, () -> pedidos.set(0, primeiro));
        assertThrows(UnsupportedOperationException.class, pedidos::clear);
    }

    @Test
    public void itensDoPedidoDevolvidoNaoPodemSerAlterados() {
        for (Pedido pedido : resultado.getPedidos()) {
            Map<String, Integer> itens = pedido.getItens();
            String sku = itens.keySet().iterator().next();

            assertThrows(UnsupportedOperationException.class, () -> itens.put("HAC-9999", 1));
            assertThrows(UnsupportedOperationException.class, () -> itens.put(sku, 999));
            assertThrows(UnsupportedOperationException.class, () -> itens.remove(sku));
            assertThrows(UnsupportedOperationException.class, itens::clear);
            assertThrows(UnsupportedOperationException.class,
                    () -> itens.entrySet().iterator().next().setValue(999));
        }
    }

    @Test
    public void valoresPorSkuDoPedidoDevolvidoNaoPodemSerAlterados() {
        for (Pedido pedido : resultado.getPedidos()) {
            Map<String, BigDecimal> valores = pedido.getValoresPorSku();
            String sku = valores.keySet().iterator().next();

            assertThrows(UnsupportedOperationException.class,
                    () -> valores.put("HAC-9999", BigDecimal.ONE));
            assertThrows(UnsupportedOperationException.class, () -> valores.put(sku, BigDecimal.ZERO));
            assertThrows(UnsupportedOperationException.class, () -> valores.remove(sku));
            assertThrows(UnsupportedOperationException.class, valores::clear);
            assertThrows(UnsupportedOperationException.class,
                    () -> valores.entrySet().iterator().next().setValue(BigDecimal.ZERO));
        }
    }

    @Test
    public void alterarOsMapasUsadosParaConstruirOPedidoNaoMudaOPedido() {
        Map<String, Integer> itens = itens("LEI-0001", 2);
        Map<String, BigDecimal> valores = new LinkedHashMap<>();
        valores.put("LEI-0001", new BigDecimal("10.00"));
        Pedido pedido = new Pedido("P-1-ana", "ana", "Mercado A", "P-1", itens, valores,
                new BigDecimal("10.00"), new BigDecimal("5.00"), new BigDecimal("15.00"));

        itens.put("LEI-0001", 99);
        itens.put("HAC-9999", 1);
        valores.put("LEI-0001", new BigDecimal("0.01"));
        valores.put("HAC-9999", new BigDecimal("0.01"));

        assertEquals(itens("LEI-0001", 2), pedido.getItens());
        assertEquals(Map.of("LEI-0001", new BigDecimal("10.00")), pedido.getValoresPorSku());
    }

    @Test
    public void pedidosDevolvidosPelaBuscaNoBancoNaoPodemSerAlterados() throws SQLException {
        try (Connection conexao = PedidoJdbcFixture.novaConexaoH2()) {
            PedidoRepositorio repo = new PedidoRepositorioJdbc(conexao);
            SistemaCompras sistema = new SistemaCompras(
                    List.of(new MercadoFake("Mercado A").preco("LEI-0001", "5.00")), repo);
            sistema.receberLista("ana", itens("LEI-0001", 2));
            sistema.fecharRodada();

            List<Pedido> pedidos = repo.buscarPorComprador("ana");
            Pedido pedido = pedidos.get(0);

            assertThrows(UnsupportedOperationException.class, () -> pedidos.add(pedido));
            assertThrows(UnsupportedOperationException.class, pedidos::clear);
            assertThrows(UnsupportedOperationException.class,
                    () -> pedido.getItens().put("LEI-0001", 999));
            assertThrows(UnsupportedOperationException.class,
                    () -> pedido.getValoresPorSku().put("LEI-0001", BigDecimal.ZERO));
        }
    }

    private static Map<String, Integer> itens(String sku, int quantidade) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put(sku, quantidade);
        return itens;
    }
}
