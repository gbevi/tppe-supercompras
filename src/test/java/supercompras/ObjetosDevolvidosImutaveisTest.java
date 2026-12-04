package supercompras;

import static org.junit.Assert.assertThrows;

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

    private static Map<String, Integer> itens(String sku, int quantidade) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put(sku, quantidade);
        return itens;
    }
}
