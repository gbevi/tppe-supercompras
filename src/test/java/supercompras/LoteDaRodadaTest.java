package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * RN-03: o lote é a soma, por SKU, das quantidades de todas as listas pendentes, e é entregue aos
 * mercados como mapa imutável. Observado pelo que os mercados recebem em {@code fecharRodada}.
 */
public class LoteDaRodadaTest {

    @Test
    public void loteSomaAsQuantidadesPorSkuEntreCompradores() {
        MercadoFake mercado = new MercadoFake("Mercado A").precoPadrao("1.00").frete("10.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        sistema.receberLista("ana", itens("LEI-0001", 2, "CAF-0003", 1));
        sistema.receberLista("bia", itens("LEI-0001", 3, "ARR-0002", 4));
        sistema.receberLista("caio", itens("LEI-0001", 999, "ARR-0002", 999));
        sistema.fecharRodada();

        Map<String, Integer> esperado = itens("LEI-0001", 1004, "ARR-0002", 1003);
        esperado.put("CAF-0003", 1);
        assertEquals("cotação", esperado, mercado.loteRecebidoNaCotacao());
        assertEquals("frete", esperado, mercado.loteRecebidoNoFrete());
        assertEquals("compra", esperado, mercado.loteRecebidoNaCompra());
    }

    // ---------- apoio ----------

    private static Map<String, Integer> itens(String sku1, int qtd1, String sku2, int qtd2) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put(sku1, qtd1);
        itens.put(sku2, qtd2);
        return itens;
    }
}
