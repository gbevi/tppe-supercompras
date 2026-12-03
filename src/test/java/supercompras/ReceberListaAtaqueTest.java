package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * RN-02, blindagem: ataques à regra "o mapa recebido não é confiável; o que foi validado é
 * exatamente o que foi guardado".
 *
 * <p>Cada teste ataca uma defesa de {@link SistemaCompras#receberLista} com um mapa que o chamador
 * altera depois, ou com uma implementação de {@code Map} maliciosa. O que foi aceito é observado
 * pelo contrato: o lote que o {@link MercadoFake} recebe e os pedidos de {@code fecharRodada}.
 */
public class ReceberListaAtaqueTest {

    private final MercadoFake mercado = new MercadoFake("Mercado A").precoPadrao("1.00").frete("10.00");
    private final SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

    // ---------- o chamador altera o mapa depois ----------

    @Test
    public void alterarOMapaDepoisDeReceberListaNaoAlteraOLoteNemOPedido() {
        Map<String, Integer> itens = lista("LEI-0001", 2);

        sistema.receberLista("ana", itens);
        itens.put("LEI-0001", 50);
        itens.put("ARR-0002", 7);
        itens.put("lei-0666", 0);
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("o lote é o que foi validado, não o mapa do chamador",
                lista("LEI-0001", 2), mercado.loteRecebidoNaCotacao());
        assertEquals(lista("LEI-0001", 2), resultado.getPedidos().get(0).getItens());
    }

    @Test
    public void esvaziarOMapaDepoisDeReceberListaNaoEsvaziaOLote() {
        Map<String, Integer> itens = lista("LEI-0001", 2);

        sistema.receberLista("ana", itens);
        itens.clear();
        sistema.fecharRodada();

        assertEquals(lista("LEI-0001", 2), mercado.loteRecebidoNaCotacao());
    }

    // ---------- apoio ----------

    /** Lista mutável com um item (LinkedHashMap, como um chamador comum faria). */
    private static Map<String, Integer> lista(String sku, Integer quantidade) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put(sku, quantidade);
        return itens;
    }
}
